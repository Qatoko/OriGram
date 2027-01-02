package org.telegram.ui.iv;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.os.Build;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessageChatArguments;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_iv;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.Cells.EditTextCell;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Cells.TextSelectionHelper;
import org.telegram.ui.Components.AIEditorAlert;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.ChatActivityEnterView;
import org.telegram.ui.Components.ChatAttachAlert;
import org.telegram.ui.Components.AttachSheetMetrics;
import androidx.recyclerview.widget.RecyclerView;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.AnimatedEmojiSpan;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.EmojiView;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.Premium.PremiumFeatureBottomSheet;
import org.telegram.ui.MessageSendPreview;
import org.telegram.ui.PremiumPreviewFragment;
import org.telegram.ui.Stories.recorder.ButtonWithCounterView;

import java.util.ArrayList;

import org.telegram.ui.iv.Latex;

public class ChatAttachAlertRichLayout extends ChatAttachAlert.AttachAlertLayout implements NotificationCenter.NotificationCenterDelegate, ChatAttachAlert.SharedListHeight {

    private final int currentAccount;
    private final RichEditorListView listView;

    private RichEditorToolbar toolbar;
    private RichCommandSuggestions commandSuggestions;
    private EmojiView emojiView;
    private boolean emojiViewVisible;
    private boolean emojiSearchOpened;
    private int emojiPadding;
    private RichEditText emojiTargetEditText;
    private int emojiTargetSelection;
    private static final int TOOLBAR_BOTTOM_INSET = 8 + 44 + 8;
    private ItemOptions menu;
    private AlertDialog discardPrompt;
    private boolean oriGramArticlePreparing;
    private int oriGramArticlePrepareGeneration;
    private Runnable pendingNestedAttachment;
    private final Runnable openNestedAttachment = this::runNestedAttachment;

    private void runNestedAttachment() {
        final Runnable next = pendingNestedAttachment;
        pendingNestedAttachment = null;
        if (next != null && isAttachedToWindow() && !parentAlert.isDismissed()
                && parentAlert.getCurrentAttachLayout() == this && !oriGramArticlePreparing) next.run();
    }

    private int currentItemTop;
    private int lockedItemTop = -1, automaticEdge = -1;
    private boolean heightLocked, restoreAutomaticPending, bodyStopsAtFullscreen, bodyGestureCandidate;
    private int resizeAnchorPadding = -1;
    private final Rect articleClipBounds = new Rect();

    private static final int DEFAULT_ATTACH_LAYOUTS =
        (1 << ChatAttachAlert.LAYOUT_TYPE_PHOTO) |
        (1 << ChatAttachAlert.LAYOUT_TYPE_MUSIC) |
        (1 << ChatAttachAlert.LAYOUT_TYPE_DOCUMENTS) |
        (1 << ChatAttachAlert.LAYOUT_TYPE_LOCATION);

    public ChatAttachAlertRichLayout(
        ChatAttachAlert alert,
        Context context,
        int currentAccount,
        Theme.ResourcesProvider resourcesProvider
    ) {
        super(alert, context, resourcesProvider);
        this.currentAccount = currentAccount;

        occupyStatusBar = true;
        occupyNavigationBar = true;

        listView = new RichEditorListView(context, currentAccount, resourcesProvider, new RichEditorListView.Delegate() {
            @Override public ItemOptions makeMenu(View anchor) { return menu = ItemOptions.makeOptions(ChatAttachAlertRichLayout.this, resourcesProvider, anchor, false, false, true); }
            @Override public void onSelectionChanged() { updateFormattingPanel(); updateToolbarBlockType(); }
            @Override public void onContentChanged() { updateSendButtonLoading(); updateSendButtonLocked(); scheduleLimitCheck(); }
            @Override public void onHistoryChanged() { updateHistoryButtons(); updateSendButtonLocked(); }
            @Override public BaseFragment attachmentHost() { return parentAlert.baseFragment; }
            @Override public void openNestedAttachment(Runnable open) {
                if (oriGramArticlePreparing || pendingNestedAttachment != null) return;
                // Keep the host's IME animation in its own window. Opening
                // another focusable dialog mid-resize steals its inset stream.
                final boolean ime = keyboardVisible || parentAlert.isImeTargetVisible()
                        || parentAlert.isKeyboardVisible();
                final boolean emoji = emojiViewVisible || emojiSearchOpened;
                final View focused = listView.findFocus();
                if (emoji) hideEmojiPopup();
                if (focused != null) {
                    parentAlert.hideSoftInput(focused);
                    requestFocus();
                }
                pendingNestedAttachment = open;
                if (ime) {
                    // The transition-end callback normally opens it. A bounded
                    // fallback covers keyboards that never deliver an end event.
                    postDelayed(openNestedAttachment, 420);
                } else if (emoji) {
                    postOnAnimation(openNestedAttachment);
                } else {
                    openNestedAttachment.run();
                }
            }
            @Override public void onSlashSuggest(RichTextCell cell, String query) {
                if (commandSuggestions == null) {
                    commandSuggestions = new RichCommandSuggestions(anchor -> menu = ItemOptions.makeOptions(ChatAttachAlertRichLayout.this, resourcesProvider, anchor, false, false, true), resourcesProvider);
                }
                commandSuggestions.update(cell, query);
            }
            @Override public void onListScrolled(int dy) { parentAlert.updateLayout(ChatAttachAlertRichLayout.this, true, dy); updateToolbarTopOffset(); updateAttachRaise(); }
            @Override public void onListLayoutUpdated() {
                final int old = currentItemTop;
                if (getCurrentItemTop() != old) parentAlert.updateLayout(ChatAttachAlertRichLayout.this, true, 0);
                updateToolbarTopOffset();
                updateAttachRaise();
            }
            @Override public void makeEditTextFocusable(RichEditText et, boolean showKeyboard) { parentAlert.makeFocusable(et, showKeyboard); }
            @Override public void onInlineButtonEditRequested(RichEditorListView.InlineButtonEdit edit, View anchor) {
                final ItemOptions options = ItemOptions.makeOptions(ChatAttachAlertRichLayout.this, resourcesProvider, anchor, false, false, true).dontFocus();
                menu = RichInlineButtonEditor.show(options, parentAlert.getBaseFragment(), getContext(), resourcesProvider, edit, true);
            }
            @Override public void onBlockButtonEditRequested(RichEditorListView.BlockButtonEdit edit, View anchor) {
                final ItemOptions options = ItemOptions.makeOptions(ChatAttachAlertRichLayout.this, resourcesProvider, anchor, false, false, true).dontFocus();
                menu = RichInlineButtonEditor.showBlock(options, parentAlert.getBaseFragment(), getContext(), resourcesProvider, edit, true);
            }
            @Override public void onReorderStart() { if (toolbar != null) toolbar.onReorderStart(); }
            @Override public boolean onReorderMove(float screenX, float screenY) { return toolbar != null && toolbar.onReorderMove(screenX, screenY); }
            @Override public void onReorderEnd() { if (toolbar != null) toolbar.onReorderEnd(); }
        });
        listView.setAdaptiveLinkDialogs(false);
        listView.setAllowTapAboveContent(false);
        listView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrollStateChanged(RecyclerView recycler, int state) {
                if (state == RecyclerView.SCROLL_STATE_IDLE && usesSharedArticleSheet()
                        && !isArticleInputPanelVisible() && !listView.hasEditorSelection()) {
                    parentAlert.onOriGramAttachmentListIdle(ChatAttachAlertRichLayout.this, recycler);
                }
            }
        });
        addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL));
        addView(listView.getOverlayView(), LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL));
        addCaptureScrolledView(listView);
        listView.seedEmptyArticle();
        listView.resetHistoryBaseline();

        setFocusable(true);
        setFocusableInTouchMode(true);
        if (Build.VERSION.SDK_INT >= 26) {
            setDefaultFocusHighlightEnabled(false);
        }
        setBackground(null);
        setForeground(null);

        toolbar = new RichEditorToolbar(context, toolbarDelegate);
        toolbar.setBackVisible(false);
        updateSendButtonLocked();
        addView(toolbar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL));
        // while the keyboard rises the layout is already resized and the toolbar still follows the keyboard below it
        toolbar.setClipChildren(false);
        setClipChildren(false);

        updateHistoryButtons();
        updateToolbarBlockType();
        updateAttachButtons(false);

        getViewTreeObserver().addOnGlobalFocusChangeListener((oldFocus, newFocus) -> updateToolbarBlockType());
    }

    private final RichEditorToolbar.Delegate toolbarDelegate = new RichEditorToolbar.Delegate() {
        @Override public Theme.ResourcesProvider getResourcesProvider() { return resourcesProvider; }
        @Override public void onBack() {}
        @Override public void onUndo() { listView.undo(); }
        @Override public void onRedo() { listView.redo(); }
        @Override public void onEmoji() { toggleEmojiPopup(); }
        @Override public void onAi() {
            new RichAIComposeSheet(getContext(), currentAccount, resourcesProvider, richMessage -> listView.addRichMessage(richMessage)).show();
        }
        @Override public void onAttach() { listView.pendingMediaRow = null; openAttach(DEFAULT_ATTACH_LAYOUTS, 0); }
        @Override public void onSend() { sendSelectedItems(true, 0, 0, 0, false); }
        @Override public boolean onSendLongClick(View anchor) { return showSendPreview(anchor); }
        @Override public void onBlockButton(int flag, View anchor) { onBlockButtonClicked(flag, anchor); }
        @Override public void onFormatting(int styleFlag) { listView.onFormattingClicked(styleFlag); }
        @Override public void onLink() { listView.onLinkClicked(); }
        @Override public void onButton(View anchor) { listView.onInlineButtonClicked(anchor); }
        @Override public void onDate() { listView.onDateClicked(); }
        @Override public void onMath() { listView.onMathClicked(); }
        @Override public void onQuote() { listView.toggleQuoteOnSelection(); updateFormattingButtons(); }
        @Override public void onAiStyle() {
            final RichEditorListView.SelectionEdit edit = listView.beginSelectionEdit();
            if (edit == null) return;
            final TLGen_RichMessage rich = edit.extractRichMessage();
            if (rich == null || rich.blocks.isEmpty()) return;
            new AIEditorAlert(getContext(), resourcesProvider)
                .setText(rich)
                .setOnUseRich(edit::replaceWith)
                .show();
        }
    };

    private void updateToolbarTopOffset() {
        if (toolbar == null) return;
        if (usesSharedArticleSheet() && (parentAlert.getCurrentAttachLayout() == this
                || parentAlert.getNextAttachLayout() == this) && parentAlert.getSheetMetrics().generation > 0) {
            final AttachSheetMetrics m = parentAlert.getSheetMetrics();
            final int minTop = m.insetTop + (m.headerRowHeight - dp(44)) / 2;
            toolbar.setTopButtonsOffset(minTop);
            toolbar.setTopButtonsTranslationY(m.headerRowTop - m.insetTop - getY());
            return;
        }
        final int minTop = parentAlert.getSafeInsetTop() + (parentAlert.getLegacyHeaderRowHeight() - dp(44)) / 2 - dp(8);
        // laid out at their top-most place, moved down to the list's top by a translation: the list's top moves every
        // frame of a scroll or a keyboard's move, and a new layout of the sheet for each frame is too heavy
        toolbar.setTopButtonsOffset(minTop);
        toolbar.setTopButtonsTranslationY(Math.max(0, firstItemTopRaw() + (int) listView.getTranslationY() - minTop));
    }

    /*
     * The editor is laid out higher with the keyboard (see onPreMeasure): its list moves from where it was to there with
     * the keyboard, by a translation that goes with the keyboard's move.
     */
    private int settledListTop = -1;
    private float listTopFrom;
    private boolean listTopMoving, listTopOpening;
    /** The list's own move when the keyboard has moved already (its inset came after it): not tied to the keyboard. */
    private android.animation.ValueAnimator listTopAnimator;
    /** Keyboard frames since the move started: none means the list moves on its own (see listTopFramesCheck). */
    private int listTopFrames;
    private final Runnable listTopFramesCheck = () -> {
        if (listTopMoving && listTopAnimator == null && listTopFrames == 0) {
            startListTopAnimator();
        }
    };

    /** Stops the list's own move and puts the list at its place. */
    private void cancelListTopMove() {
        listView.removeCallbacks(listTopFramesCheck);
        if (listTopAnimator != null) {
            final android.animation.ValueAnimator animator = listTopAnimator;
            listTopAnimator = null;
            animator.cancel();
        }
        listTopMoving = false;
        setListTopProgress(1f);
    }

    private void applyListTopMove(float visibility) {
        if (listTopAnimator != null) {
            return;
        }
        setListTopProgress(listTopOpening ? visibility : 1f - visibility);
    }

    /** The list's own move to its new place. */
    private void startListTopAnimator() {
        final android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofFloat(0f, 1f);
        animator.addUpdateListener(a -> {
            if (listTopAnimator == a) {
                setListTopProgress((float) a.getAnimatedValue());
            }
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (listTopAnimator == animation) {
                    listTopAnimator = null;
                    listTopMoving = false;
                    setListTopProgress(1f);
                }
            }
        });
        animator.setDuration(250);
        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        listTopAnimator = animator;
        animator.start();
    }

    private void setListTopProgress(float progress) {
        final float translation = listTopMoving ? listTopFrom * (1f - Utilities.clamp(progress, 1f, 0f)) : 0;
        if (listView.getTranslationY() != translation) {
            listView.setTranslationY(translation);
            updateArticleBodyClip(parentAlert.getSheetMetrics());
            parentAlert.updateLayout(this, false, 0);
            updateToolbarTopOffset();
        }
    }

    private int firstItemTopRaw() {
        if (listView.getChildCount() <= 0) return listView.getPaddingTop();
        int top = Integer.MAX_VALUE;
        for (int i = 0; i < listView.getChildCount(); i++) {
            final View child = listView.getChildAt(i);
            if (listView.getChildAdapterPosition(child) >= 0 && child.getTop() < top) {
                top = child.getTop();
            }
        }
        return top == Integer.MAX_VALUE ? listView.getPaddingTop() : top;
    }

    private void updateHistoryButtons() {
        if (toolbar != null) {
            toolbar.setHistoryEnabled(listView.canUndo(), listView.canRedo());
        }
    }

    public boolean confirmHeaderDismiss() {
        return checkDiscard();
    }

    private boolean checkDiscard() {
        if (listView == null) return true;
        if (listView.hasAnyText()) {
            if (discardPrompt != null && discardPrompt.isShowing()) return false;
            discardPrompt = new AlertDialog.Builder(getContext(), resourcesProvider)
                .setTitle(getString(R.string.ArticleSaveDraftTitle))
                .setMessage(getString(R.string.ArticleSaveDraftMessage))
                .setNegativeButton(getString(R.string.Delete), (di, w) -> {
                    parentAlert.dismiss();
                })
                .setPositiveButton(getString(R.string.Save), (di, w) -> {
                    persistDraft();
                    parentAlert.dismiss();
                })
                .makeRed(AlertDialog.BUTTON_NEGATIVE)
                .show();
            return false;
        }
        return true;
    }

    private boolean persistDraft() {
        if (!(parentAlert.baseFragment instanceof ChatActivity)) return false;
        final ChatActivity chatActivity = (ChatActivity) parentAlert.baseFragment;
        if (!listView.canUndo()) return false;
        final TLGen_RichMessage rich = listView.buildDraftRichMessage();
        AccountInstance.getInstance(currentAccount).getMediaDataController().saveDraft(
            chatActivity.getDialogId(),
            chatActivity.getDraftThreadId(),
            "",
            null,
            null,
            null,
            null,
            0,
            false,
            false,
            rich
        );
        if (chatActivity.getChatActivityEnterView() != null) {
            chatActivity.getChatActivityEnterView().setRichDraftPreview(rich);
        }
        return true;
    }

    @Override
    public boolean onDismissWithTouchOutside() {
        if (!checkDiscard()) {
            return false;
        }
        return super.onDismissWithTouchOutside();
    }

    @Override
    public boolean onDismiss() {
        if (oriGramArticlePreparing) return true;
        pendingNestedAttachment = null;
        removeCallbacks(openNestedAttachment);
        if (listView != null) {
            listView.clearContent();
        }
        return super.onDismiss();
    }

    private void onBlockButtonClicked(int flag, View v) {
        final BlockRow row = listView.findFocusedRow();
        switch (flag) {
            case RichEditorToolbar.BLOCK_TEXT:
                showTextTypeMenu(row, v);
                break;
            case RichEditorToolbar.BLOCK_LIST:
                showListMenu(row, v);
                break;
            case RichEditorToolbar.BLOCK_TABLE:
                RichTableCell table = listView.activeCellSelectionTable;
                if (table == null) {
                    final RichTableCell focused = listView.findFocusedTableCell();
                    if (focused != null && focused.getModel() != null) {
                        final TLGen_PageTableCell cur = listView.focusedCellOf(focused);
                        if (cur != null) {
                            listView.enterCellSelectionMode(focused, cur);
                            table = focused;
                        }
                    }
                }
                if (table != null && table.getModel() != null && table.hasCellSelection()) {
                    listView.showTableCellMenu(table);
                } else {
                    listView.addBlock(RichTextCell.newEmptyTable(2, 2));
                }
                break;
            case RichEditorToolbar.BLOCK_MATH: {
                final TL_iv.pageBlockMath math = row != null && row.block instanceof TL_iv.pageBlockMath ? (TL_iv.pageBlockMath) row.block : null;
                showEditLatexSheet(getContext(), math == null || TextUtils.isEmpty(math.source) ? "" : math.source, source -> {
                    if (math != null) {
                        math.source = source;
                        listView.adapter.update(false);
                    } else {
                        final TL_iv.pageBlockMath newMath = new TL_iv.pageBlockMath();
                        newMath.source = source;
                        listView.addBlock(newMath);
                    }
                }, resourcesProvider);
                break;
            }
            case RichEditorToolbar.BLOCK_DETAILS:
                listView.insertDetails();
                break;
        }
    }

    private void showTextTypeMenu(BlockRow row, View v) {
        if (menu != null) {
            menu.dismiss();
        }
        final ItemOptions o = ItemOptions.makeOptions(this, resourcesProvider, v, true).dontFocus();
        final ItemOptions headers = o.makeSwipeback();
        final boolean premiumLock = !MessagesController.getInstance(currentAccount).richEditorAllowed() && !UserConfig.getInstance(currentAccount).isPremium();

        headers.add(R.drawable.ic_ab_back, getString(R.string.Back), () -> o.closeSwipeback());
        headers.addGap();
        addHeadingItem(headers, row, new TL_iv.pageBlockHeading1(), R.drawable.iv_h1, getString(R.string.ArticleHeading1), SharedConfig.fontSize + 2, o);
        addHeadingItem(headers, row, new TL_iv.pageBlockHeading2(), R.drawable.iv_h2, getString(R.string.ArticleHeading2), SharedConfig.fontSize + 1, o);
        addHeadingItem(headers, row, new TL_iv.pageBlockHeading3(), R.drawable.iv_h3, getString(R.string.ArticleHeading3), SharedConfig.fontSize, o);
        addHeadingItem(headers, row, new TL_iv.pageBlockHeading4(), R.drawable.iv_h4, getString(R.string.ArticleHeading4), SharedConfig.fontSize - 1, o);
        addHeadingItem(headers, row, new TL_iv.pageBlockHeading5(), R.drawable.iv_h5, getString(R.string.ArticleHeading5), SharedConfig.fontSize - 2, o);
        addHeadingItem(headers, row, new TL_iv.pageBlockHeading6(), R.drawable.iv_h6, getString(R.string.ArticleHeading6), SharedConfig.fontSize - 3, o);

        o.addChecked(row != null && RichEditorListView.isHeading(row.block), new RichEditor.RequiresPremiumDrawable(getContext(), R.drawable.iv_h1).setPremium(premiumLock), getString(R.string.ArticleHeading), () -> o.openSwipeback(headers));
        o.addChecked(row != null && row.block instanceof TL_iv.pageBlockParagraph, R.drawable.iv_text, getString(R.string.ArticleText), () -> listView.turnIntoKeepList(row, new TL_iv.pageBlockParagraph()));
        o.addChecked(row != null && row.block instanceof TL_iv.pageBlockBlockquote, R.drawable.iv_quote, getString(R.string.ArticleQuote), () -> listView.turnInto(row, RichEditorListView.newBlockquote(), 0, 0, false, false));
        o.addChecked(row != null && row.block instanceof TL_iv.pageBlockPullquote, new RichEditor.RequiresPremiumDrawable(getContext(), R.drawable.iv_pullquote).setPremium(premiumLock), getString(R.string.ArticlePullquote), () -> listView.turnInto(row, RichEditorListView.newPullquote(), 0, 0, false, false));
        o.addChecked(row != null && row.block instanceof TL_iv.pageBlockPreformatted, R.drawable.iv_code, getString(R.string.ArticleCode), () -> listView.turnIntoKeepList(row, new TL_iv.pageBlockPreformatted()));
        o.addChecked(row != null && row.block instanceof TL_iv.pageBlockFooter, new RichEditor.RequiresPremiumDrawable(getContext(), R.drawable.iv_footer).setPremium(premiumLock), getString(R.string.ArticleFooter), () -> listView.turnIntoKeepList(row, new TL_iv.pageBlockFooter()));
        menu = o.show();
    }

    private void addHeadingItem(ItemOptions headers, BlockRow row, TL_iv.PageBlock block, int icon, String label, int textSize, ItemOptions root) {
        headers.addChecked(row != null && row.block.getClass() == block.getClass(), icon, label, () -> { listView.turnIntoKeepList(row, block); root.dismiss(); });
        headers.getLast().textView.setTypeface(AndroidUtilities.getTypeface("fonts/mw_bold.ttf"));
        headers.getLast().textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, textSize);
    }

    private void showListMenu(BlockRow row, View v) {
        if (menu != null) {
            menu.dismiss();
        }
        final ItemOptions o = ItemOptions.makeOptions(this, resourcesProvider, v).dontFocus();
        o
            .addChecked(row == null || !row.isInList(), R.drawable.field_carret_empty, getString(R.string.ArticleNone), () -> listView.turnIntoList(row, 0))
            .addChecked(row != null && row.isInList() && !row.isChecklist() && !row.isOrdered(), R.drawable.iv_list, getString(R.string.ArticleListBulleted), () -> listView.turnIntoList(row, 1))
            .addChecked(row != null && row.isInList() && !row.isChecklist() && row.isOrdered(), R.drawable.iv_ordered_list, getString(R.string.ArticleListNumbered), () -> listView.turnIntoList(row, 2))
            .addChecked(row != null && row.isInList() && row.isChecklist() && !row.isOrdered(), R.drawable.iv_todo, getString(R.string.ArticleListTodo), () -> listView.turnIntoList(row, 3))
            .addChecked(row != null && row.block instanceof TL_iv.pageBlockDetails, R.drawable.iv_details, getString(R.string.ArticleToggleBlock), listView::insertDetails);
        final boolean canIndent = listView.canIndentSelection();
        final boolean canOutdent = listView.canOutdentSelection();
        if (canIndent || canOutdent) {
            o.addGap();
            if (canIndent) o.add(R.drawable.iv_list_tab, getString(R.string.ArticleIndent), () -> { listView.indentSelection(false); o.dismiss(); });
            if (canOutdent) o.add(R.drawable.iv_list_untab, getString(R.string.ArticleOutdent), () -> { listView.indentSelection(true); o.dismiss(); });
        }
        menu = o.forceTop(true).show();
    }

    private void updateFormattingPanel() {
        if (toolbar == null) return;
        final boolean show = listView.isInSelectionMode() && listView.selectionHasInlineFormattable();
        toolbar.showFormattingPanel(show, true);
        if (show) updateFormattingButtons();
    }

    private void updateFormattingButtons() {
        final TextSelectionHelper.ArticleTextSelectionHelper textSelectionHelper = listView.getTextSelectionHelper();
        if (toolbar == null || textSelectionHelper == null || !textSelectionHelper.isInSelectionMode()) return;
        toolbar.setQuoteState(listView.isSelectionQuoted());
        if (listView.isTableSelection()) { updateFormattingButtonsTable(); return; }
        if (listView.isCaptionSelection()) { updateFormattingButtonsCaption(); return; }
        final int sCell = textSelectionHelper.getStartCell();
        final int eCell = textSelectionHelper.getEndCell();
        final int sOff = textSelectionHelper.getStartOffset();
        final int eOff = textSelectionHelper.getEndOffset();
        final boolean valid = sCell >= 0 && eCell >= 0 && eCell >= sCell && eCell < listView.itemRows.size();
        int mask = 0;
        if (valid) {
            for (final int flag : STYLE_FLAGS) {
                if (listView.isStyleFullyApplied(flag, sCell, sOff, eCell, eOff)) mask |= flag;
            }
        }
        toolbar.setFormattingState(mask,
            valid && listView.isLinkApplied(sCell, sOff, eCell, eOff),
            valid && listView.isDateApplied(sCell, sOff, eCell, eOff),
            valid && sCell == eCell,
            listView.canCreateInlineButtonOnSelection(),
            !listView.isSelectionAllHeadings());
    }

    private void updateFormattingButtonsTable() {
        final TextSelectionHelper.ArticleTextSelectionHelper textSelectionHelper = listView.getTextSelectionHelper();
        final int pos = textSelectionHelper.getStartCell();
        final int sChild = textSelectionHelper.getStartChildPosition();
        final int eChild = textSelectionHelper.getEndChildPosition();
        final int sOff = textSelectionHelper.getStartOffset();
        final int eOff = textSelectionHelper.getEndOffset();
        int mask = 0;
        for (final int flag : STYLE_FLAGS) {
            if (listView.isStyleFullyAppliedTable(flag, pos, sChild, sOff, eChild, eOff)) mask |= flag;
        }
        final boolean single = sChild == eChild;
        final RichEditText et = single ? listView.tableEditText(pos, sChild) : null;
        final int from = Math.max(0, Math.min(sOff, eOff));
        final int to = et == null ? 0 : Math.max(0, Math.min(Math.max(sOff, eOff), et.length()));
        toolbar.setFormattingState(mask,
            et != null && from < to && RichTextStyle.hasLink(et.getText(), from, to),
            et != null && from < to && RichTextStyle.hasDate(et.getText(), from, to),
            single,
            listView.canCreateInlineButtonOnSelection(),
            true);
    }

    private void updateFormattingButtonsCaption() {
        final TextSelectionHelper.ArticleTextSelectionHelper textSelectionHelper = listView.getTextSelectionHelper();
        final int pos = textSelectionHelper.getStartCell();
        final RichEditText et = listView.captionEditText(pos);
        final int sOff = textSelectionHelper.getStartOffset();
        final int eOff = textSelectionHelper.getEndOffset();
        final int from = et == null ? 0 : Math.max(0, Math.min(Math.min(sOff, eOff), et.length()));
        final int to = et == null ? 0 : Math.max(0, Math.min(Math.max(sOff, eOff), et.length()));
        int mask = 0;
        if (et != null && from < to) {
            for (final int flag : STYLE_FLAGS) {
                if ((et.getCurrentStyle(from, to) & flag) != 0) mask |= flag;
            }
        }
        toolbar.setFormattingState(mask,
            et != null && from < to && RichTextStyle.hasLink(et.getText(), from, to),
            et != null && from < to && RichTextStyle.hasDate(et.getText(), from, to),
            true,
            listView.canCreateInlineButtonOnSelection(),
            true);
    }

    private static final int[] STYLE_FLAGS = {
        RichTextStyle.BOLD, RichTextStyle.ITALIC, RichTextStyle.UNDERLINE, RichTextStyle.STRIKE,
        RichTextStyle.SPOILER, RichTextStyle.MONO, RichTextStyle.SUBSCRIPT, RichTextStyle.SUPERSCRIPT
    };

    private void updateToolbarBlockType() {
        if (toolbar == null) return;
        final BlockRow row;
        final TextSelectionHelper.ArticleTextSelectionHelper textSelectionHelper = listView.getTextSelectionHelper();
        if (textSelectionHelper != null && textSelectionHelper.isInSelectionMode()) {
            final int sCell = textSelectionHelper.getStartCell();
            final int eCell = textSelectionHelper.getEndCell();
            row = sCell == eCell ? listView.rowForCell(sCell) : null;
        } else {
            row = listView.findFocusedRow();
        }
        int type;
        if (listView.findFocusedTableCell() != null) {
            type = RichEditorToolbar.BLOCK_TABLE;
        } else if (row == null) {
            type = 0;
        } else if (row.isChecklist() || row.isInList() || row.isOrdered() || row.block instanceof TL_iv.pageBlockDetails) {
            type = RichEditorToolbar.BLOCK_LIST;
        } else if (row.block instanceof TL_iv.pageBlockTable) {
            type = RichEditorToolbar.BLOCK_TABLE;
        } else if (row.block instanceof TL_iv.pageBlockMath) {
            type = RichEditorToolbar.BLOCK_MATH;
        } else if (RichEditorListView.isHeading(row.block)
            || row.block instanceof TL_iv.pageBlockParagraph
            || row.block instanceof TL_iv.pageBlockPreformatted
            || row.block instanceof TL_iv.pageBlockBlockquote
            || row.block instanceof TL_iv.pageBlockPullquote) {
            type = RichEditorToolbar.BLOCK_TEXT;
        } else {
            type = 0;
        }
        int icon = 0;
        if (row != null) {
            if (type == RichEditorToolbar.BLOCK_TEXT) {
                if (row.block instanceof TL_iv.pageBlockHeading1) icon = R.drawable.iv_h1;
                else if (row.block instanceof TL_iv.pageBlockHeading2) icon = R.drawable.iv_h2;
                else if (row.block instanceof TL_iv.pageBlockHeading3) icon = R.drawable.iv_h3;
                else if (row.block instanceof TL_iv.pageBlockHeading4) icon = R.drawable.iv_h4;
                else if (row.block instanceof TL_iv.pageBlockHeading5) icon = R.drawable.iv_h5;
                else if (row.block instanceof TL_iv.pageBlockHeading6) icon = R.drawable.iv_h6;
                else if (row.block instanceof TL_iv.pageBlockPreformatted) icon = R.drawable.iv_code;
                else if (row.block instanceof TL_iv.pageBlockBlockquote) icon = R.drawable.iv_quote;
                else if (row.block instanceof TL_iv.pageBlockPullquote) icon = R.drawable.iv_pullquote;
                else if (row.block instanceof TL_iv.pageBlockFooter) icon = R.drawable.iv_footer;
            } else if (type == RichEditorToolbar.BLOCK_LIST) {
                if (row.isChecklist()) icon = R.drawable.iv_todo;
                else if (row.isOrdered()) icon = R.drawable.iv_ordered_list;
            }
        }
        toolbar.setSelectedBlockType(type, icon);
    }

    public TextSelectionHelper.ArticleTextSelectionHelper getTextSelectionHelper() {
        return listView.getTextSelectionHelper();
    }

    private boolean sendButtonShown;

    private void updateSendButton(boolean animated) {
        updateAttachButtons(animated);
    }

    private boolean controlsAttachButtons() {
        final ChatAttachAlert.AttachAlertLayout next = parentAlert.getNextAttachLayout();
        return (next != null ? next : parentAlert.getCurrentAttachLayout()) == this;
    }

    private void updateAttachButtons(boolean animated) {
        final boolean hide = shouldHideBottomButtons();
        if (controlsAttachButtons()) parentAlert.setTypeButtonsHidden(hide, animated);
        attachRaise = attachRaiseTarget(hide);
        layoutBottomPanels();
        if (attachButtonsShown == hide) {
            attachButtonsShown = !hide;
            requestLayout();
        }
    }

    private int attachRaiseTarget(boolean hidden) {
        return hidden || parentAlert.pinnedToTop ? 0 : parentAlert.getTypeButtonsHeight();
    }

    private void updateAttachRaise() {
        final int raise = attachRaiseTarget(shouldHideBottomButtons());
        if (attachRaise != raise) {
            attachRaise = raise;
            layoutBottomPanels();
        }
    }

    private boolean attachButtonsShown = true;
    private boolean fullscreenAttachButtonsHidden;
    private int attachRaise;
    private boolean keyboardVisible;

    private int bottomNavInset() {
        return keyboardVisible || emojiPadding > 0 ? 0 : parentAlert.getSafeInsetBottom();
    }

    private int emojiVisibleHeight() {
        return emojiSearchOpened ? dp(245) : emojiPadding;
    }

    private int lastAttachRise;
    private void layoutBottomPanels() {
        final int emojiVisible = emojiVisibleHeight();
        if (emojiView != null) {
            emojiView.setTranslationY(emojiViewVisible ? (emojiPadding - emojiVisible) + (emojiSearchOpened ? keyboardLag : 0) : 0);
        }
        if (toolbar != null) {
            float inset = emojiViewVisible ? emojiVisible : bottomNavInset();
            if (!emojiViewVisible || emojiSearchOpened) {
                inset -= keyboardLag;
            }
            toolbar.getBottomContainer().animate().cancel();
            toolbar.getBottomContainer().setTranslationY(-inset);

            if (lastAttachRise != attachRaise) {
                toolbar.getBottomInnerContainer().animate()
                    .translationY(-(lastAttachRise = attachRaise))
                    .setDuration(320)
                    .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
                    .start();
            }
        }
    }

    @Override
    public boolean hasLocalBackAction() {
        return emojiSearchOpened || emojiViewVisible || listView.hasEditorSelection()
                || menu != null && menu.isShown() || listView.hasAnyText();
    }

    @Override
    public boolean onBackPressed() {
        if (oriGramArticlePreparing) return true;
        if (pendingNestedAttachment != null) {
            pendingNestedAttachment = null;
            removeCallbacks(openNestedAttachment);
            return true;
        }
        if (menu != null && menu.isShown()) {
            menu.dismiss();
            menu = null;
            return true;
        }
        if (emojiSearchOpened) {
            closeEmojiSearch();
            return true;
        }
        if (emojiViewVisible) {
            hideEmojiPopup();
            return true;
        }
        if (listView.deselectIfAny()) {
            return true;
        }
        if (!checkDiscard()) {
            return true;
        }
        return super.onBackPressed();
    }

    @Override
    public boolean usesSimpleHeader() {
        return false;
    }

    @Override
    protected void collectCaptureViews(ArrayList<View> out) {
        out.add(listView);
        out.add(listView.getOverlayView());
    }

    @Override
    public int needsActionBar() {
        return 0;
    }

    @Override
    public boolean shouldHideBottomButtons() {
        return listView.hasAnyText() || emojiViewVisible
                || usesSharedArticleSheet() && fullscreenAttachButtonsHidden;
    }

    @Override
    public boolean disableBottomFade() {
        return true;
    }

    @Override public RecyclerView getKeyboardList() {
        return listView;
    }

    private boolean usesSharedArticleSheet() {
        return parentAlert.isOriGramChatAttachment();
    }

    public boolean isArticleInputPanelVisible() {
        return keyboardVisible || emojiViewVisible || emojiSearchOpened || parentAlert.isImeTargetVisible();
    }

    // The parent adds the layout margin and subtracts the two 11dp offsets.
    private int fullscreenItemTop() {
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) getLayoutParams();
        return dp(22) - (lp == null ? 0 : lp.topMargin);
    }

    private int sharedHeaderSpace() {
        return parentAlert.getHeaderRowHeight() + dp(12);
    }

    private int fullscreenFirstRowTop() {
        return parentAlert.getSafeInsetTop() + sharedHeaderSpace();
    }

    @Override public boolean isHeightLocked() {
        return heightLocked && !isArticleInputPanelVisible();
    }

    @Override public boolean hasManualHeight() {
        return lockedItemTop >= 0 && !isArticleInputPanelVisible();
    }

    @Override public void toggleHeightMode() {
        if (!usesSharedArticleSheet() || isArticleInputPanelVisible()) return;
        if (heightLocked) {
            heightLocked = false;
            restoreAutomaticHeight();
        } else {
            beginHeaderResize(parentAlert.getSheetMetrics().sheetTop);
            heightLocked = true;
        }
        parentAlert.getSheetContainer().invalidate();
    }

    @Override public void beginHeaderResize(float top) {
        if (!usesSharedArticleSheet() || isArticleInputPanelVisible()) return;
        listView.stopScroll();
        restoreAutomaticPending = false;
        if (lockedItemTop < 0) {
            resizeAnchorPadding = Math.round(top) + sharedHeaderSpace() - getTop();
        }
        resizeHeader(top);
    }

    @Override public void resizeHeader(float top) {
        if (!usesSharedArticleSheet() || isArticleInputPanelVisible()) return;
        final AttachSheetMetrics m = parentAlert.getSheetMetrics();
        final int edge = Math.round(Math.max(m.insetTop,
                Math.min(top, Math.max(m.insetTop, m.containerHeight - dp(8)))));
        final int itemTop = edge - m.insetTop + fullscreenItemTop();
        if (lockedItemTop == itemTop) return;
        lockedItemTop = itemTop;
        requestLayout();
        parentAlert.updateLayout(this, false, 0);
    }

    @Override public void finishHeaderResize() {
        if (!heightLocked) restoreAutomaticHeight();
    }

    private void restoreAutomaticHeight() {
        if (lockedItemTop < 0) return;
        listView.stopScroll();
        automaticEdge = parentAlert.getSafeInsetTop() + lockedItemTop - fullscreenItemTop();
        restoreAutomaticPending = true;
        requestLayout();
    }

    @Override
    public void onSheetMetricsChanged(AttachSheetMetrics metrics) {
        super.onSheetMetricsChanged(metrics);
        updateArticleBodyClip(metrics);
        updateToolbarTopOffset();
        if (usesSharedArticleSheet() && parentAlert.getCurrentAttachLayout() == this
                && parentAlert.getNextAttachLayout() == null) {
            // Match the shared pickers' 12dp fullscreen morph and its midpoint pin.
            // The article owns these tabs because text and emoji also hide them.
            final boolean hidden = metrics.sheetTop <= metrics.insetTop + dp(6);
            if (fullscreenAttachButtonsHidden != hidden) {
                fullscreenAttachButtonsHidden = hidden;
                updateAttachButtons(true);
                return;
            }
        }
        updateAttachRaise();
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        updateArticleBodyClip(parentAlert.getSheetMetrics());
        if (restoreAutomaticPending && !isArticleInputPanelVisible()) {
            restoreAutomaticPending = false;
            lockedItemTop = -1;
            parentAlert.updateLayout(this, false, 0);
        }
    }

    /**
     * Clip the article's body at the live header edge, in each child's local coordinates.
     * A Canvas clip recorded in this layout's display list can survive a parent-only
     * geometry update and cut off rows at an earlier sheet height.
     */
    private void updateArticleBodyClip(AttachSheetMetrics m) {
        if (listView == null) return;
        final boolean active = m != null && m.generation > 0 && usesSharedArticleSheet()
                && (parentAlert.getCurrentAttachLayout() == this || parentAlert.getNextAttachLayout() == this);
        float edge = 0f;
        if (active) {
            final float full = Math.max(0f, Math.min(1f, 1f - (m.sheetTop - m.insetTop) / dp(12)));
            // Reveal behind the header continuously as the sheet reaches fullscreen.
            edge = (m.headerRowTop + m.headerRowHeight) * (1f - full);
        }
        applyArticleBodyClip(listView, edge, active);
        applyArticleBodyClip(listView.getOverlayView(), edge, active);
    }

    private void applyArticleBodyClip(View child, float edge, boolean active) {
        if (child == null) return;
        final int top = active && edge > 0f
                ? Math.max(0, Math.min(child.getHeight(), Math.round(edge - getY() - child.getY()))) : 0;
        final boolean hadClip = child.getClipBounds(articleClipBounds);
        if (top == 0) {
            if (hadClip) child.setClipBounds(null);
            return;
        }
        final int width = child.getWidth(), height = child.getHeight();
        if (hadClip && articleClipBounds.left == 0 && articleClipBounds.top == top
                && articleClipBounds.right == width && articleClipBounds.bottom == height) return;
        articleClipBounds.set(0, top, width, height);
        child.setClipBounds(articleClipBounds);
    }

    @Override
    public int getListTopPadding() {
        return listView.getPaddingTop() - parentAlert.getSafeInsetTop() - (usesSharedArticleSheet() ? parentAlert.getHeaderRowHeight() : parentAlert.getLegacyHeaderRowHeight());
    }

    @Override
    public int getCurrentItemTop() {
        if (usesSharedArticleSheet()) {
            final View first = listView.layoutManager.findViewByPosition(0);
            final int raw = firstItemTopRaw();
            if (!listTopMoving && listView.getTranslationY() == 0 && !parentAlert.isKeyboardAnimating()
                    && !parentAlert.isKeyboardTransitionPending()) settledListTop = raw;
            final int visibleTop = raw + Math.round(listView.getTranslationY());
            listView.setTopGlowOffset(Math.max(0, visibleTop));
            if (hasManualHeight()) return currentItemTop = lockedItemTop;
            final int offset = first != null || listView.getChildCount() == 0
                    ? Math.max(0, visibleTop - fullscreenFirstRowTop()) : 0;
            return currentItemTop = fullscreenItemTop() + offset;
        }
        if (listView.getChildCount() <= 0) {
            listView.setTopGlowOffset(currentItemTop = listView.getPaddingTop());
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
            if (position >= 0 && child.getTop() < top) {
                top = child.getTop();
            }
        }
        if (top == Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        if (!listTopMoving && listView.getTranslationY() == 0 && !parentAlert.isKeyboardAnimating() && !parentAlert.isKeyboardTransitionPending()) {
            // the place before a keyboard's move (its new layout comes before the move starts)
            settledListTop = top;
        }
        // where the list is seen (see applyListTopMove)
        top += (int) listView.getTranslationY();
        listView.setTopGlowOffset(Math.max(0, top));
        final int adjusted = top - parentAlert.getSafeInsetTop();
        int newOffset = dp(7);
        if (adjusted >= dp(7) && hadFirstChild) {
            newOffset = adjusted;
        }
        return currentItemTop = newOffset;
    }

    @Override
    public int getFirstOffset() {
        return getListTopPadding() + dp(56);
    }

    private boolean ignoreLayout;

    @Override
    public void requestLayout() {
        if (ignoreLayout) {
            return;
        }
        super.requestLayout();
    }

    @Override
    public void onPreMeasure(int availableWidth, int availableHeight) {
        final boolean wasKeyboardVisible = keyboardVisible;
        // laid out for where the keyboard goes (a predicted hide gives the height back at once)
        keyboardVisible = parentAlert.isImeTargetVisible();
        if (!keyboardVisible && wasKeyboardVisible) {
            listView.resetSelectionTouchHistory();
            if (menu != null) {
                menu.dismiss();
                menu = null;
            }
        }
        int paddingTop;
        if (usesSharedArticleSheet()) {
            final int inset = parentAlert.getSafeInsetTop();
            final int minimum = parentAlert.getContactsMinimumTop(availableHeight);
            final boolean input = keyboardVisible || emojiPadding > dp(20);
            if (automaticEdge < 0) automaticEdge = inset + Math.round(Math.max(0, availableHeight - inset)
                    * (parentAlert.isLandscapeSheet() ? 1f / 3.5f : .4f));
            final int auto = Math.max(inset, Math.min(minimum, automaticEdge));
            final int manual = lockedItemTop >= 0 ? inset + lockedItemTop - fullscreenItemTop() : auto;
            paddingTop = sharedHeaderSpace() + (input ? inset : Math.max(inset, Math.min(minimum, manual)));
            parentAlert.setAllowNestedScroll(!input && !hasManualHeight());
            if (!input && (hasManualHeight() || restoreAutomaticPending)
                    && (listView.getPaddingTop() != paddingTop || resizeAnchorPadding >= 0)) {
                final View first = listView.getChildCount() == 0 ? null : listView.getChildAt(0);
                final int position = first == null ? RecyclerView.NO_POSITION : listView.getChildAdapterPosition(first);
                final int anchor = resizeAnchorPadding >= 0 ? resizeAnchorPadding : listView.getPaddingTop();
                if (position != RecyclerView.NO_POSITION) {
                    listView.layoutManager.scrollToPositionWithOffset(position,
                            position == 0 && resizeAnchorPadding >= 0 ? 0 : first.getTop() - anchor);
                }
                resizeAnchorPadding = -1;
            }
        } else if (keyboardVisible || emojiPadding > dp(20)) {
            paddingTop = dp(52);
            parentAlert.setAllowNestedScroll(false);
        } else {
            if (parentAlert.isLandscapeSheet()) {
                paddingTop = (int) (availableHeight / 3.5f);
            } else {
                paddingTop = (availableHeight / 5 * 2);
            }
            paddingTop -= dp(52);
            if (paddingTop < 0) {
                paddingTop = 0;
            }
            parentAlert.setAllowNestedScroll(true);
        }
        if (!usesSharedArticleSheet()) paddingTop += parentAlert.getSafeInsetTop() + parentAlert.getLegacyHeaderRowHeight();

        final boolean hideAttachButtons = shouldHideBottomButtons();
        if (controlsAttachButtons()) {
            // Other sheet paths can change the strip visibility without updating its flag.
            parentAlert.setTypeButtonsHidden(hideAttachButtons, false);
        }
        final int attachButtonsExtra = hideAttachButtons ? 0 : parentAlert.getTypeButtonsHeight();
        final int paddingBottom = bottomNavInset() + dp(TOOLBAR_BOTTOM_INSET + 50) + attachButtonsExtra + emojiPadding;
        listView.setInsets(bottomNavInset(), 0, emojiPadding);
        if (listView.getPaddingTop() != paddingTop || listView.getPaddingBottom() != paddingBottom) {
            ignoreLayout = true;
            listView.setPaddingWithoutRequestLayout(0, paddingTop, 0, paddingBottom);
            ignoreLayout = false;
        }
        updateToolbarTopOffset();
    }

    @Override
    public void scrollToTop() {
        listView.smoothScrollToPosition(0);
    }

    @Override
    public void setTranslationY(float translationY) {
        super.setTranslationY(translationY);
        if (listView != null) updateArticleBodyClip(parentAlert.getSheetMetrics());
        parentAlert.getSheetContainer().invalidate();
        invalidate();
    }

    /** How far (px) the keyboard still is below its target while it moves (negative while it goes down). */
    private float keyboardLag;

    @Override
    public int getImeMode() {
        // the editor's toolbar and its emoji panel are placed against the keyboard
        return IME_RESIZE;
    }

    @Override
    public boolean allowsImePrediction() {
        // laid out for a predicted hide at once, the list and the toolbar move with it (see onKeyboardTransitionStart)
        return true;
    }

    @Override
    public void onKeyboardTransitionStart(boolean keyboardVisible) {
        super.onKeyboardTransitionStart(keyboardVisible);
        if (!keyboardVisible) listView.resetSelectionTouchHistory();
        this.keyboardVisible = keyboardVisible;
        // the toolbar starts where the panels are (the keyboard's first frame may come later)
        keyboardLag = parentAlert.getKeyboardTransitionLag();
        // the list starts where it was seen (its new place is laid out already)
        final int now = firstItemTopRaw();
        final float seen = settledListTop >= 0 && !listTopMoving ? settledListTop : now + listView.getTranslationY();
        listTopFrom = listView.getChildCount() > 0 ? seen - now : 0;
        listTopOpening = keyboardVisible;
        listTopMoving = listTopFrom != 0;
        if (listTopAnimator != null) {
            final android.animation.ValueAnimator animator = listTopAnimator;
            listTopAnimator = null;
            animator.cancel();
        }
        applyListTopMove(keyboardVisible ? 0f : 1f);
        listTopFrames = 0;
        if (listTopMoving) {
            // no keyboard frame by the next frame (the keyboard had moved already): the list goes there on its own
            listView.removeCallbacks(listTopFramesCheck);
            listView.postOnAnimation(listTopFramesCheck);
        }
        layoutBottomPanels();
        if (keyboardVisible && emojiViewVisible && !emojiSearchOpened) {
            hideEmojiPopup();
        }
        updateToolbarTopOffset();
    }

    @Override
    public void onKeyboardTransition(float visibility, float lag) {
        super.onKeyboardTransition(visibility, lag);
        keyboardLag = lag;
        listTopFrames++;
        applyListTopMove(visibility);
        layoutBottomPanels();
    }

    @Override
    public void onKeyboardTransitionEnd() {
        super.onKeyboardTransitionEnd();
        keyboardLag = 0;
        listView.removeCallbacks(listTopFramesCheck);
        if (listTopAnimator == null) {
            if (listTopMoving && listTopFrames == 0) {
                // the move ended with no keyboard frame: the list goes on its own
                startListTopAnimator();
            } else {
                listTopMoving = false;
                applyListTopMove(1f);
            }
        }
        // where the keyboard went (a predicted hide ends before the keyboard's inset comes)
        keyboardVisible = parentAlert.isImeTargetVisible();
        layoutBottomPanels();
        updateToolbarTopOffset();
        if (!keyboardVisible && pendingNestedAttachment != null) {
            removeCallbacks(openNestedAttachment);
            postOnAnimation(openNestedAttachment);
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (oriGramArticlePreparing) return true;
        if (listView.ownsArticleMediaDragTouch(ev)) {
            cancelSharedBodyGesture(ev);
            if (listView.takeArticleMediaDragChildCancel()) {
                final MotionEvent cancel = MotionEvent.obtain(ev);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                try { super.dispatchTouchEvent(cancel); } finally { cancel.recycle(); }
            }
            return listView.handleArticleMediaDragTouch(ev);
        }
        if (listView.textSelectionHelper.isInSelectionMode() && listView.textSelectionOverlay.onTouchEvent(ev)) {
            cancelSharedBodyGesture(ev);
            return true;
        }
        final int top = (emojiSearchOpened && emojiView != null ? (int) emojiView.getY() : getHeight() - emojiPadding) - dp(8 + 44 + 8) - attachRaise;
        if (ev.getAction() == MotionEvent.ACTION_DOWN && emojiViewVisible && ev.getY() < top) {
            hideEmojiPopup();
        }
        if ((ev.getAction() != MotionEvent.ACTION_DOWN || (ev.getY() > dp(8 + 44 + 8) && ev.getY() < top))
            && listView.textSelectionOverlay.checkOnTap(ev)) {
            ev.setAction(MotionEvent.ACTION_CANCEL);
        }
        final int action = ev.getActionMasked();
        final boolean allowBody = usesSharedArticleSheet() && !isArticleInputPanelVisible()
                && !listView.hasEditorSelection() && (menu == null || !menu.isShown());
        if (action == MotionEvent.ACTION_DOWN) {
            final AttachSheetMetrics m = parentAlert.getSheetMetrics();
            bodyGestureCandidate = allowBody && ev.getY() >= m.headerRowTop + m.headerRowHeight - getY()
                    && ev.getY() < top;
            bodyStopsAtFullscreen = m.sheetTop <= m.insetTop + dp(1) && listView.canScrollVertically(-1);
        }
        if (bodyGestureCandidate) {
            if (!allowBody || action == MotionEvent.ACTION_POINTER_DOWN) {
                cancelSharedBodyGesture(ev);
            } else {
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) bodyGestureCandidate = false;
                if (parentAlert.onOriGramSharedListGesture(this, listView, ev, this::cancelArticleListTouch,
                        bodyStopsAtFullscreen, 0)) return true;
            }
        }
        if (ev.getY() < top && listView.handleSelectionTouch(ev)) {
            return true;
        }
        return super.dispatchTouchEvent(ev);
    }

    private void cancelArticleListTouch(MotionEvent cancel) {
        listView.handleSelectionTouch(cancel);
        super.dispatchTouchEvent(cancel);
    }

    private void cancelSharedBodyGesture(MotionEvent event) {
        if (!bodyGestureCandidate) return;
        bodyGestureCandidate = false;
        final MotionEvent cancel = MotionEvent.obtain(event);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        try {
            parentAlert.onOriGramSharedListGesture(this, listView, cancel,
                    this::cancelArticleListTouch, bodyStopsAtFullscreen, 0);
        } finally {
            cancel.recycle();
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent ev) {
        if (oriGramArticlePreparing && ev.getKeyCode() != KeyEvent.KEYCODE_BACK) return true;
        if (ev.getAction() == KeyEvent.ACTION_DOWN && ev.getKeyCode() == KeyEvent.KEYCODE_S && ev.isCtrlPressed()) {
            saveDraftWithBulletin();
            return true;
        }
        if (listView.handleKeyEvent(ev)) return true;
        return super.dispatchKeyEvent(ev);
    }

    private void saveDraftWithBulletin() {
        if (!(parentAlert.baseFragment instanceof ChatActivity)) return;
        if (!listView.canUndo()) return;
        if (persistDraft()) {
            BulletinFactory.of(toolbar, resourcesProvider)
                .createSimpleBulletin(R.raw.contact_check, getString(R.string.RichEditorDraftSaved))
                .show();
        }
    }

    @Override
    public void onShow(ChatAttachAlert.AttachAlertLayout previousLayout) {
        parentAlert.actionBar.setTitle("");
        fullscreenAttachButtonsHidden = false;
        listView.adapter.update(false);
        updateAttachButtons(false);
        post(this::updateToolbarTopOffset);
    }

    @Override
    public void onKeyboardReset() {
        listView.resetSelectionTouchHistory();
        cancelListTopMove();
        settledListTop = -1;
    }

    @Override
    public void onSheetWindowSizeChanged() {
        // the place seen belongs to the other size: a move that starts next starts from where the list is seen
        settledListTop = -1;
        if (!heightLocked && lockedItemTop < 0) automaticEdge = -1;
    }

    @Override
    public void onHide() {
        pendingNestedAttachment = null;
        removeCallbacks(openNestedAttachment);
        if (oriGramArticlePreparing) {
            oriGramArticlePreparing = false;
            ++oriGramArticlePrepareGeneration;
            updateSendButtonLoading();
        }
        // a move of the list goes on while the layout fades out (it stops once hidden)
        settledListTop = -1;
        if (commandSuggestions != null) commandSuggestions.hide();
        if (emojiViewVisible) hideEmojiPopup();
        if (sendButtonShown) {
            sendButtonShown = false;
            parentAlert.showSendButtonOnly(false, true);
        }
    }

    private boolean oriGramCanQueueArticle() {
        if (!(parentAlert.baseFragment instanceof ChatActivity)) return false;
        final ChatActivity chat = (ChatActivity) parentAlert.baseFragment;
        final SendMessageChatArguments args = chat.getMessageChatSendParams();
        return !chat.isInScheduleMode() && chat.getSendMonoForumPeerId() == 0
                && MessagesController.getInstance(currentAccount).richEditorAllowed()
                && (args == null || args.welcomeMessageChatId == 0
                && args.quickReplyShortcut == null && args.quickReplyShortcutId == 0);
    }

    private boolean oriGramArticleOffline() {
        final int state = org.telegram.tgnet.ConnectionsManager.getInstance(currentAccount).getConnectionState();
        return !org.telegram.messenger.ApplicationLoader.isNetworkOnline()
                || state != org.telegram.tgnet.ConnectionsManager.ConnectionStateConnected
                && state != org.telegram.tgnet.ConnectionsManager.ConnectionStateUpdating;
    }

    public boolean sendSelectedItems(boolean notify, int scheduleDate, int scheduleRepeatPeriod, long effectId, boolean invertMedia) {
        if (oriGramArticlePreparing) return true;
        if (isSendLocked()) {
            showConversionSheet();
            return false;
        }
        if (!listView.hasAnyText()) {
            return false;
        }
        if (!listView.isWithinLimits()) {
            updateSendButtonEnabled();
            return true;
        }
        final boolean pending = listView.hasPendingUploads();
        if (scheduleDate == 0 && oriGramCanQueueArticle() && (pending || oriGramArticleOffline())) {
            if (listView.hasLocalArticlePreparation()) {
                listView.showArticleLocalPreparation();
            } else {
                oriGramStageArticle(notify, effectId);
            }
            return true;
        }
        if (pending) {
            listView.showArticleQueueUnavailable();
            return true;
        }
        if (!MessagesController.getInstance(currentAccount).richEditorAllowed()) {
            // non-premium user with non-lossy content: send it as a simple message via the composer
            if (parentAlert.baseFragment instanceof ChatActivity) {
                final ChatActivityEnterView enterView = ((ChatActivity) parentAlert.baseFragment).getChatActivityEnterView();
                if (enterView != null) {
                    enterView.sendConvertedRichAsSimple(listView.toSimpleMessage(), notify, scheduleDate, scheduleRepeatPeriod);
                    parentAlert.dismiss(true);
                    return true;
                }
            }
            return false;
        }
        ArrayList<TL_iv.PageBlock> sendBlocks = listView.flattenRowsToBlocks();
        if (sendBlocks.isEmpty()) {
            return false;
        }
        ArrayList<TLRPC.Photo> sendPhotos = listView.collectPhotos();
        ArrayList<TLRPC.Document> sendDocs = listView.collectDocuments();
        final ArrayList<TLGen_InputUser> sendUsers = RichMessageButtonUsers.collect(currentAccount, sendBlocks);
        long monoForumPeerId = 0;
        MessageObject replyToMsg = null;
        MessageObject replyToTopMsg = null;
        ChatActivity.ReplyQuote replyQuote = null;
        SendMessageChatArguments sendMessageChatArguments = null;
        if (parentAlert.baseFragment instanceof ChatActivity) {
            ChatActivity ca = (ChatActivity) parentAlert.baseFragment;
            replyToMsg = ca.getReplyMessage();
            replyToTopMsg = ca.getThreadMessage();
            replyQuote = ca.getReplyingQuote();
            monoForumPeerId = ca.getSendMonoForumPeerId();
            sendMessageChatArguments = ca.getMessageChatSendParams();
        }
        SendMessagesHelper.prepareSendingArticle(
            AccountInstance.getInstance(parentAlert.currentAccount),
            sendBlocks,
            sendPhotos,
            sendDocs,
            sendUsers,
            false,
            parentAlert.getDialogId(),
            replyToMsg,
            replyToTopMsg,
            replyQuote,
            notify,
            scheduleDate,
            scheduleRepeatPeriod,
            sendMessageChatArguments,
            effectId,
            monoForumPeerId,
            0
        );
        if (parentAlert.baseFragment instanceof ChatActivity) {
            final ChatActivityEnterView enterView = ((ChatActivity) parentAlert.baseFragment).getChatActivityEnterView();
            if (enterView != null) {
                enterView.onRichEditorSent(notify, scheduleDate, scheduleRepeatPeriod);
            }
        }
        parentAlert.dismiss(true);
        return true;
    }

    private void oriGramStageArticle(boolean notify, long effectId) {
        final OriGramArticleUploadPlan snapshot = listView.capturePendingArticle();
        if (snapshot == null) {
            listView.showArticleQueueError(false);
            return;
        }
        final ChatActivity chat = (ChatActivity) parentAlert.baseFragment;
        final long dialogId = parentAlert.getDialogId();
        final MessageObject reply = chat.getReplyMessage();
        final MessageObject thread = chat.getThreadMessage();
        final ChatActivity.ReplyQuote quote = chat.getReplyingQuote();
        final SendMessageChatArguments args = chat.getMessageChatSendParams();
        final int generation = ++oriGramArticlePrepareGeneration;
        oriGramArticlePreparing = true;
        if (emojiViewVisible || emojiSearchOpened) hideEmojiPopup();
        final View focused = listView.findFocus();
        if (focused != null) {
            parentAlert.hideSoftInput(focused);
            requestFocus();
        }
        updateSendButtonLoading();
        Utilities.globalQueue.postRunnable(() -> {
            OriGramArticleUploadPlan staged = null;
            try {
                staged = snapshot.stage();
            } catch (Exception e) {
                org.telegram.messenger.FileLog.e(e);
            }
            final OriGramArticleUploadPlan result = staged;
            AndroidUtilities.runOnUIThread(() -> {
                if (!oriGramArticlePreparing || generation != oriGramArticlePrepareGeneration) {
                    if (result != null) Utilities.globalQueue.postRunnable(result::deleteStagedFiles);
                    return;
                }
                oriGramArticlePreparing = false;
                updateSendButtonLoading();
                if (parentAlert.isDismissed() || parentAlert.getCurrentAttachLayout() != this) {
                    if (result != null) Utilities.globalQueue.postRunnable(result::deleteStagedFiles);
                    return;
                }
                if (result == null) {
                    listView.showArticleQueueError(false);
                    return;
                }
                final boolean accepted = AccountInstance.getInstance(currentAccount).getSendMessagesHelper()
                        .oriGramSendPreparedArticle(result, dialogId, reply, thread, quote, notify, args, effectId);
                if (!accepted) {
                    Utilities.globalQueue.postRunnable(result::deleteStagedFiles);
                    listView.showArticleQueueError(true);
                    return;
                }
                final ChatActivityEnterView enterView = chat.getChatActivityEnterView();
                if (enterView != null) enterView.onRichEditorSent(notify, 0, 0);
                parentAlert.dismiss(true);
            });
        });
    }

    private MessageSendPreview messageSendPreview;

    private boolean showSendPreview(View view) {
        if (!UserConfig.getInstance(currentAccount).isPremium()) {
            new PremiumFeatureBottomSheet(parentAlert.baseFragment, getContext(), currentAccount, PremiumPreviewFragment.PREMIUM_FEATURE_RICH_EDITOR, true).show();
            return true;
        }
        if (!listView.hasAnyText()) return false;
        if (listView.hasPendingUploads()) return false;
        if (!listView.isWithinLimits()) { updateSendButtonEnabled(); return false; }

        final ArrayList<TL_iv.PageBlock> previewBlocks = listView.flattenRowsToBlocks();
        if (previewBlocks.isEmpty()) return false;

        final ChatActivity chatActivity = parentAlert.baseFragment instanceof ChatActivity ? (ChatActivity) parentAlert.baseFragment : null;

        if (messageSendPreview != null) {
            messageSendPreview.dismiss(false);
            messageSendPreview = null;
        }
        messageSendPreview = new MessageSendPreview(getContext(), resourcesProvider);
        messageSendPreview.setOnDismissListener(di -> messageSendPreview = null);

        final long dialogId = parentAlert.getDialogId();
        final MessageObject replyToMsg = chatActivity != null ? chatActivity.getReplyMessage() : null;

        TLRPC.TL_message message = new TLRPC.TL_message();
        message.id = 0;
        message.out = true;
        message.peer_id = MessagesController.getInstance(currentAccount).getPeer(dialogId);
        message.from_id = MessagesController.getInstance(currentAccount).getPeer(UserConfig.getInstance(currentAccount).getClientUserId());
        message.flags2 |= TLObject.FLAG_13;
        message.rich_message = new TLGen_RichMessage();
        message.rich_message.blocks = previewBlocks;
        message.rich_message.photos = listView.collectPhotos();
        message.rich_message.documents = listView.collectDocuments();
        if (replyToMsg != null && !replyToMsg.isTopicMainMessage) {
            TLRPC.TL_messageReplyHeader reply_to = new TLRPC.TL_messageReplyHeader();
            reply_to.flags |= 16;
            reply_to.reply_to_msg_id = replyToMsg.getId();
            message.reply_to = reply_to;
        }

        MessageObject messageObject = new MessageObject(currentAccount, message, false, false);
        if (replyToMsg != null && !replyToMsg.isTopicMainMessage) {
            messageObject.replyMessageObject = replyToMsg;
        }
        messageObject.sendPreview = true;
        messageObject.isOutOwnerCached = true;
        messageObject.generateLayout(null);
        messageObject.notime = true;

        ArrayList<MessageObject> messages = new ArrayList<>();
        messages.add(messageObject);
        messageSendPreview.setMessageObjects(messages);

        final ChatActivityEnterView.SendButton sendButton = toolbar.getSendButton();
        sendButton.setScaleX(1.0f);
        sendButton.setScaleY(1.0f);
        final ChatActivityEnterView.SendButton previewSendButton = messageSendPreview.setSendButton(sendButton, true, v -> {
            sendSelectedItems(true, 0, 0, 0, false);
            if (messageSendPreview != null) {
                messageSendPreview.dismiss(true);
                messageSendPreview = null;
            }
        });
        if (previewSendButton != null) {
            previewSendButton.setBackground(RichEditor.withShadow(Theme.createRoundRectDrawable(dp(22), getThemedColor(Theme.key_featuredStickers_addButton))));
            messageSendPreview.setSendButtonWidth(dp(44));
        }

        ItemOptions options = ItemOptions.makeOptions(this, resourcesProvider, sendButton);

        final boolean self = chatActivity != null && UserObject.isUserSelf(chatActivity.getCurrentUser());
        final boolean scheduleButtonValue = chatActivity != null && chatActivity.canScheduleMessage();
        if (scheduleButtonValue) {
            options.add(R.drawable.msg_calendar2, getString(self ? R.string.SetReminder : R.string.ScheduleMessage), () -> {
                AlertsCreator.createScheduleDatePickerDialog(parentAlert.baseFragment.getParentActivity(), dialogId, new AlertsCreator.ScheduleDatePickerDelegate() {
                    @Override
                    public void didSelectDate(boolean notify, int scheduleDate, int scheduleRepeatPeriod) {
                        sendSelectedItems(notify, scheduleDate, scheduleRepeatPeriod, 0, false);
                        if (messageSendPreview != null) {
                            messageSendPreview.dismissInstant();
                            messageSendPreview = null;
                        }
                    }
                }, resourcesProvider);
            });

            if (!self && dialogId > 0) {
                options.add(R.drawable.msg_online, getString(R.string.SendWhenOnline), () -> {
                    sendSelectedItems(true, 0x7FFFFFFE, 0, 0, false);
                    if (messageSendPreview != null) {
                        messageSendPreview.dismiss(false);
                        messageSendPreview = null;
                    }
                });
            }
        }

        if (!self) {
            options.add(R.drawable.input_notify_off, getString(R.string.SendWithoutSound), () -> {
                sendSelectedItems(false, 0, 0, 0, false);
                if (messageSendPreview != null) {
                    messageSendPreview.dismiss(true);
                    messageSendPreview = null;
                }
            });
        }
        options.setupSelectors();
        messageSendPreview.setItemOptions(options);

        messageSendPreview.show();

        try {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
        } catch (Exception ignore) {}

        return true;
    }

    private void openAttach(int allowedLayouts, int initialLayoutType) {
        listView.openAttach(allowedLayouts, initialLayoutType);
    }

    public void onExternalMediaPicked(Intent data) {
        if (data == null || data.getData() == null) return;
        listView.attachExternalMedia(data.getData());
    }

    public void onExternalDocumentPicked(Intent data) {
        if (listView != null) listView.onExternalDocumentsResult(data);
    }

    public void onExternalArticleCameraPicked(boolean success, Intent data) {
        if (listView != null) listView.onExternalArticleCameraResult(success, data);
    }

    private void updateSendButtonLoading() {
        if (toolbar != null) {
            toolbar.setSendLoading(oriGramArticlePreparing || listView.hasLocalArticlePreparation()
                    || listView.hasPendingUploads() && !oriGramCanQueueArticle());
        }
        updateSendButton(true);
    }

    private final Runnable limitCheckRunnable = this::updateSendButtonEnabled;

    private void scheduleLimitCheck() {
        AndroidUtilities.cancelRunOnUIThread(limitCheckRunnable);
        AndroidUtilities.runOnUIThread(limitCheckRunnable, 1000);
    }

    private void updateSendButtonEnabled() {
        if (toolbar != null) toolbar.setSendEnabled(listView.isWithinLimits());
    }

    private void updateSendButtonLocked() {
        if (toolbar != null) {
            final boolean premiumLocked = !MessagesController.getInstance(currentAccount).richEditorAllowed()
                && !UserConfig.getInstance(currentAccount).isPremium();
            toolbar.getSendButton().setLocked(premiumLocked && listView.isLossy());
            toolbar.setPremiumLocked(premiumLocked);
        }
    }

    private boolean isSendLocked() {
        return !MessagesController.getInstance(currentAccount).richEditorAllowed()
            && !UserConfig.getInstance(currentAccount).isPremium()
            && listView.isLossy();
    }

    private void showConversionSheet() {
        RichEditor.openConversionSheet(getContext(), listView::convertToSimple, () -> {
            if (!UserConfig.getInstance(currentAccount).isPremium()) {
                new PremiumFeatureBottomSheet(parentAlert.baseFragment, getContext(), currentAccount, PremiumPreviewFragment.PREMIUM_FEATURE_RICH_EDITOR, true).show();
            }
        }, resourcesProvider);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.currentUserPremiumStatusChanged);
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.didUpdateConnectionState);
        updateSendButtonLocked();
        updateSendButtonLoading();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.currentUserPremiumStatusChanged);
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.didUpdateConnectionState);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.currentUserPremiumStatusChanged) {
            updateSendButtonLocked();
            updateSendButtonLoading();
        } else if (id == NotificationCenter.didUpdateConnectionState && account == currentAccount && !oriGramArticlePreparing) {
            if (!oriGramArticleOffline()) listView.retryDeferredArticleUploads();
            updateSendButtonLoading();
        }
    }

    private int getEmojiPanelHeight() {
        int h = parentAlert.sizeNotifierFrameLayout.measureKeyboardHeight();
        if (h <= 0) {
            h = MessagesController.getGlobalEmojiSettings().getInt(
                parentAlert.isWindowLandscape() ? "kbd_height_land3" : "kbd_height", dp(200));
        }
        if (h <= 0) h = dp(200);
        return h + parentAlert.getSafeInsetBottom();
    }

    private void createEmojiView() {
        if (emojiView != null) return;
        emojiView = new EmojiView(parentAlert.baseFragment, true, false, false, getContext(), true, null, parentAlert.sizeNotifierFrameLayout, true, resourcesProvider, false);
        emojiView.setVisibility(GONE);
        emojiView.fixBottomTabContainerTranslation = false;
        emojiView.setBottomInset(parentAlert.getSafeInsetBottom());
        emojiView.hideBottomTabContainerBackground();
        emojiView.setDelegate(new EmojiView.EmojiViewDelegate() {
            @Override
            public void onSearchOpenClose(int type) {
                if (type != 0) {
                    final RichEditText focused = listView.getFocusedEditTextOrNull();
                    if (focused != null) {
                        emojiTargetEditText = focused;
                        emojiTargetSelection = Math.max(0, focused.getSelectionEnd());
                    }
                }
                emojiSearchOpened = type != 0;
                layoutBottomPanels();
            }
            @Override
            public boolean isSearchOpened() {
                return emojiSearchOpened;
            }
            @Override
            public boolean onBackspace() {
                final RichEditText et = resolveEmojiTarget();
                if (et == null || et.length() == 0) return false;
                et.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
                return true;
            }
            @Override
            public void onEmojiSelected(String symbol) {
                final RichEditText et = resolveEmojiTarget();
                if (et == null) return;
                final int i = resolveEmojiTargetOffset(et);
                try {
                    final CharSequence cs = Emoji.replaceEmoji(symbol, et.getPaint().getFontMetricsInt(), false, null);
                    et.setText(et.getText().insert(i, cs));
                    final int j = i + cs.length();
                    et.setSelection(j, j);
                    if (et == emojiTargetEditText) emojiTargetSelection = j;
                } catch (Exception ignore) {}
            }
            @Override
            public void onCustomEmojiSelected(long documentId, TLRPC.Document document, String emoticon, boolean isRecent) {
                final RichEditText et = resolveEmojiTarget();
                if (et == null) return;
                final int i = resolveEmojiTargetOffset(et);
                try {
                    final SpannableString spannable = new SpannableString(emoticon == null ? "😀" : emoticon);
                    final AnimatedEmojiSpan span = document != null
                        ? new AnimatedEmojiSpan(document, et.getPaint().getFontMetricsInt())
                        : new AnimatedEmojiSpan(documentId, et.getPaint().getFontMetricsInt());
                    span.cacheType = AnimatedEmojiDrawable.getCacheTypeForEnterView();
                    spannable.setSpan(span, 0, spannable.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    et.setText(et.getText().insert(i, spannable));
                    final int j = i + spannable.length();
                    et.setSelection(j, j);
                    if (et == emojiTargetEditText) emojiTargetSelection = j;
                } catch (Exception ignore) {}
            }
        });
        addView(emojiView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, getEmojiPanelHeight(), Gravity.BOTTOM | Gravity.FILL_HORIZONTAL));
    }

    private RichEditText resolveEmojiTarget() {
        final RichEditText focused = listView.getFocusedEditTextOrNull();
        if (focused != null) {
            emojiTargetEditText = focused;
            emojiTargetSelection = Math.max(0, focused.getSelectionEnd());
            return focused;
        }
        return emojiTargetEditText != null ? emojiTargetEditText : listView.findFocusedEditText();
    }

    private int resolveEmojiTargetOffset(RichEditText et) {
        if (et == emojiTargetEditText && listView.getFocusedEditTextOrNull() != et) {
            return Math.min(emojiTargetSelection, et.length());
        }
        return Math.max(0, et.getSelectionEnd());
    }

    private void toggleEmojiPopup() {
        if (emojiViewVisible) {
            final RichEditText et = listView.findFocusedEditText();
            if (et != null) {
                et.requestEditFocus();
                parentAlert.showSoftInput(et);
            }
            hideEmojiPopup(true);
        } else {
            showEmojiPopup();
        }
    }

    private void showEmojiPopup() {
        createEmojiView();
        final int h = getEmojiPanelHeight();
        final android.widget.FrameLayout.LayoutParams lp = (android.widget.FrameLayout.LayoutParams) emojiView.getLayoutParams();
        lp.height = h;
        emojiView.setLayoutParams(lp);
        emojiView.setTranslationY(0);
        emojiView.setVisibility(VISIBLE);
        emojiViewVisible = true;
        emojiPadding = h;
        final RichEditText et = listView.findFocusedEditText();
        if (et != null) parentAlert.hideSoftInput(et);
        if (toolbar != null) toolbar.setEmojiOpened(true);
        updateAttachButtons(false);
        requestLayout();
    }

    private void hideEmojiPopup() {
        hideEmojiPopup(false);
    }

    private void hideEmojiPopup(boolean keepKeyboard) {
        if (emojiSearchOpened) {
            emojiSearchOpened = false;
            if (emojiView != null) {
                emojiView.closeSearch(false);
                if (!keepKeyboard) emojiView.hideSearchKeyboard();
            }
        }
        emojiTargetEditText = null;
        if (emojiView != null) {
            emojiView.setTranslationY(0);
            emojiView.setVisibility(GONE);
        }
        emojiViewVisible = false;
        emojiPadding = 0;
        if (toolbar != null) toolbar.setEmojiOpened(false);
        updateAttachButtons(false);
        requestLayout();
    }

    private void closeEmojiSearch() {
        if (!emojiSearchOpened) return;
        emojiSearchOpened = false;
        if (emojiView != null) {
            emojiView.closeSearch(false);
            emojiView.hideSearchKeyboard();
        }
        layoutBottomPanels();
    }

    @Override
    public void onHidden() {
        cancelListTopMove();
        settledListTop = -1;
    }

    @Override
    public void onDestroy() {
        oriGramArticlePreparing = false;
        ++oriGramArticlePrepareGeneration;
        pendingNestedAttachment = null;
        removeCallbacks(openNestedAttachment);
        if (discardPrompt != null) {
            if (discardPrompt.isShowing()) discardPrompt.dismiss();
            discardPrompt = null;
        }
        if (messageSendPreview != null) {
            messageSendPreview.dismissInstant();
            messageSendPreview = null;
        }
        if (commandSuggestions != null) {
            commandSuggestions.hide();
        }
        if (listView != null) {
            listView.clearContent();
        }
        if (emojiView != null) {
            emojiView.onDestroy();
        }
    }

    public static void showEditLatexSheet(Context context, String initialSource, Utilities.Callback<String> whenDone, Theme.ResourcesProvider resourcesProvider) {
        final BottomSheet.Builder b = new BottomSheet.Builder(context, true, resourcesProvider);

        final LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);

        final String[] source = new String[] { initialSource == null ? "" : initialSource };
        final ImageView previewView = new ImageView(context);
        previewView.setPadding(dp(4), dp(4), dp(4), dp(4));
        ThemeBind.fillBackground(previewView, Theme.createRoundRectDrawable(dp(8), Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider), .05f)), ThemeBind.multAlpha(Theme.key_windowBackgroundWhiteBlackText, .05f), resourcesProvider);
        final FrameLayout previewContainer = new FrameLayout(context);
        previewContainer.addView(previewView, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        final HorizontalScrollView previewScroll = new HorizontalScrollView(context);
        previewScroll.setHorizontalScrollBarEnabled(false);
        previewScroll.setClipToPadding(false);
        previewScroll.setFillViewport(true);
        previewScroll.setVisibility(View.GONE);
        previewScroll.addView(previewContainer, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        layout.addView(previewScroll, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 12, 2, 12, 0));

        final ButtonWithCounterView button = new ButtonWithCounterView(context, resourcesProvider).setRound();

        final boolean[] sentDone = new boolean[] { false };
        final boolean[] error = new boolean[] { false };
        final int[] shiftDp = new int[] { 6 };
        final Utilities.Callback2<String, Utilities.Callback2<Bitmap, Boolean>> generate = (src, done) -> {
            Utilities.themeQueue.postRunnable(() -> {
                if (!TextUtils.equals(src, source[0])) {
                    // a newer edit has queued its own render
                    return;
                }
                boolean err = false;
                Bitmap bitmap = null;
                Latex r = Latex.render(src, dp(26), false);
                if (r == null) {
                    err = true;
                    r = Latex.render(getString(R.string.ArticleLatexError), dp(26), false);
                }
                if (r != null) {
                    bitmap = r.bitmap;
                }
                final boolean finalError = err;
                final Bitmap finalBitmap = bitmap;
                AndroidUtilities.runOnUIThread(() -> {
                    done.run(finalBitmap, finalError);
                });
            });
        };
        final Runnable update = () -> {
            if (TextUtils.isEmpty(source[0].trim())) {
                previewScroll.setVisibility(View.GONE);
                button.setEnabled(false);
                return;
            }
            final boolean wasError = error[0];
            final String currentSource = source[0];
            generate.run(currentSource, (bitmap, err) -> {
                if (!TextUtils.equals(currentSource, source[0])) return;
                if (err) {
                    ThemeBind.colorFilter(previewView, Theme.key_text_RedBold, resourcesProvider, PorterDuff.Mode.SRC_IN);
                    if (!wasError) {
                        AndroidUtilities.shakeViewSpring(previewView, shiftDp[0] = -shiftDp[0]);
                    }
                } else {
                    ThemeBind.colorFilter(previewView, Theme.key_windowBackgroundWhiteBlackText, resourcesProvider, PorterDuff.Mode.SRC_IN);
                }
                if (bitmap != null) {
                    previewView.setImageBitmap(bitmap);
                }
                button.setEnabled(!err);
                previewScroll.setVisibility(bitmap != null ? View.VISIBLE : View.GONE);
                error[0] = err;
            });
        };

        final EditTextCell editCell = new EditTextCell(context, getString(R.string.ArticleLatexEquation), true, false, -1, resourcesProvider);
        editCell.editText.setImeOptions(EditorInfo.IME_ACTION_DONE);
        editCell.editText.setMaxLines(5);
        ThemeBind.fillBackground(editCell, Theme.createRoundRectDrawable(dp(24), Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider)), ThemeBind.of(Theme.key_windowBackgroundWhite), resourcesProvider);
        editCell.setText(source[0]);
        editCell.editText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                source[0] = s.toString();
                update.run();
            }
        });
        layout.addView(editCell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.FILL_HORIZONTAL, 12, 8, 12, 0));

        button.setText(getString(R.string.Done));
        layout.addView(button, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, Gravity.TOP | Gravity.FILL_HORIZONTAL, 12, 12, 12, 12));

        update.run();

        b.setCustomView(layout);
        b.setOnPreDismissListener(d -> {
            editCell.editText.clearFocus();
            AndroidUtilities.hideKeyboard(editCell.editText);

            if (!sentDone[0] && !error[0] && !TextUtils.equals(initialSource, source[0])) {
                sentDone[0] = true;
                whenDone.run(source[0]);
            }
        });
        final BottomSheet sheet = b.show();
        sheet.setBackgroundColorKey(Theme.key_windowBackgroundGray);
        sheet.fixNavigationBarKey(Theme.key_windowBackgroundGray);
        button.setOnClickListener(v -> {
            if (!button.isEnabled()) return;
            if (!sentDone[0]) {
                sentDone[0] = true;
                whenDone.run(source[0]);
            }
            sheet.dismiss();
        });

        AndroidUtilities.runOnUIThread(() -> {
            editCell.editText.requestFocus();
            AndroidUtilities.showKeyboard(editCell.editText);
        }, 200);
    }

}
