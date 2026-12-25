package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.TranslateController.normalizeLanguage;

import org.telegram.messenger.FileLog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.ClickableSpan;
import android.text.style.URLSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.math.MathUtils;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;


import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.RichMessageLayout;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.TranslateController;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.XiaomiUtilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_iv;
import org.telegram.ui.ActionBar.ActionBarMenuSubItem;
import org.telegram.ui.ActionBar.ActionBarPopupWindow;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Cells.TextSelectionHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

public class TranslateAlert2 extends BottomSheet implements NotificationCenter.NotificationCenterDelegate {

    private Integer reqId;
    private int translationGeneration;
    private android.os.CancellationSignal oriGramTranslationSignal;
    private Runnable oriGramTranslationTimeout;
    private boolean oriGramProtectedText, oriGramStarted;
    // 0 means the saved default. A one-shot choice belongs only to this sheet.
    private int oriGramProviderOverride;
    private int lastSuccessfulProviderOverride;
    private int[] providerChoices = new int[0];
    private String[] providerNames = new String[0];

    private int oriGramEffectiveProvider() {
        return oriGramProviderOverride == 0 ? SharedConfig.translationProvider() : oriGramProviderOverride;
    }
    private CharSequence reqText;
    private ArrayList<TLRPC.MessageEntity> reqMessageEntities;
    private TLRPC.InputPeer reqPeer;
    private int reqMessageId;
    private boolean reqSum;
    private TL_iv.RichMessage reqRichMessage;
    private RichMessageLayout.PreviewView richLoadingPreviewView;
    private RichMessageLayout.PreviewView richPreviewView;

    private String fromLanguage, toLanguage;
    private String prevToLanguage;

    private HeaderView headerView;
    private LoadingTextView loadingTextView;
    private FrameLayout textViewContainer;
    private LinkSpanDrawable.LinksTextView textView;
    private Drawable textSelectHandleLeft, textSelectHandleRight;
    private int lastHandleColor;

    private boolean sheetTopNotAnimate;
    private RecyclerListView listView;
    private LinearLayoutManager layoutManager;
    private PaddedAdapter adapter;

    private TextSelectionHelper.ArticleTextSelectionHelper textSelectionHelper;
    private TextSelectionHelper.TextSelectionOverlay textSelectionOverlay;


    private BaseFragment fragment;
    private Utilities.CallbackReturn<URLSpan, Boolean> onLinkPress;
    private boolean firstTranslation = true;

    public TranslateAlert2(
        Context context,
        String fromLanguage, String toLanguage,
        CharSequence text, ArrayList<TLRPC.MessageEntity> entities,
        Theme.ResourcesProvider resourcesProvider
    ) {
        this(context, fromLanguage, toLanguage, text, entities, null, 0, false, null, resourcesProvider);
    }

    private TranslateAlert2(
        Context context,
        String fromLanguage, String toLanguage,
        CharSequence text, ArrayList<TLRPC.MessageEntity> entities, TLRPC.InputPeer peer, int messageId, boolean sum,
        TL_iv.RichMessage richMessage,
        Theme.ResourcesProvider resourcesProvider
    ) {
        super(context, false, resourcesProvider);

        backgroundPaddingLeft = 0;

        fixNavigationBar();

        this.reqText = text;
        this.reqMessageEntities = entities;
        this.reqPeer = peer;
        this.reqMessageId = messageId;
        this.reqSum = sum;
        this.reqRichMessage = richMessage;

        this.fromLanguage = fromLanguage;
        this.toLanguage = toLanguage;

        containerView = new ContainerView(context);
        sheetTopAnimated = new AnimatedFloat(containerView, 320, CubicBezierInterpolator.EASE_OUT_QUINT);

        loadingTextView = new LoadingTextView(context);
        loadingTextView.setPadding(dp(22), dp(12), dp(22), dp(6));
        loadingTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, SharedConfig.fontSize);
        ThemeBind.textColor(loadingTextView, Theme.key_dialogTextBlack, resourcesProvider);
        ThemeBind.linkTextColor(loadingTextView, ThemeBind.multAlpha(Theme.key_dialogTextBlack, .2f), resourcesProvider);
        loadingTextView.setText(Emoji.replaceEmoji(text == null ? "" : text.toString(), loadingTextView.getPaint().getFontMetricsInt(), true));

        textViewContainer = new FrameLayout(context) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), heightMeasureSpec);
            }
        };
        textView = new LinkSpanDrawable.LinksTextView(context, resourcesProvider);
        textView.setDisablePaddingsOffsetY(true);
        textView.setPadding(dp(22), dp(12), dp(22), dp(6));
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, SharedConfig.fontSize);
        ThemeBind.textColor(textView, Theme.key_dialogTextBlack, resourcesProvider);
        ThemeBind.linkTextColor(textView, Theme.key_chat_messageLinkIn, resourcesProvider);
        textView.setTextIsSelectable(true);
        ThemeBind.highlightColor(textView, Theme.key_chat_inTextSelectionHighlight, resourcesProvider);
        int handleColor = lastHandleColor = getThemedColor(Theme.key_chat_TextSelectionCursor);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !XiaomiUtilities.isMIUI()) {
                Drawable left = textView.getTextSelectHandleLeft();
                left.setColorFilter(handleColor, PorterDuff.Mode.SRC_IN);
                textView.setTextSelectHandleLeft(left);
                textSelectHandleLeft = left;

                Drawable right = textView.getTextSelectHandleRight();
                right.setColorFilter(handleColor, PorterDuff.Mode.SRC_IN);
                textView.setTextSelectHandleRight(right);
                textSelectHandleRight = right;
            }
        } catch (Exception e) {}
        textViewContainer.addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        if (reqRichMessage != null) {
            richLoadingPreviewView = new RichMessageLayout.PreviewView(context, currentAccount, resourcesProvider);
            richLoadingPreviewView.setPadding(dp(22), dp(12), dp(22), dp(6));
            richLoadingPreviewView.set(reqRichMessage);
            richLoadingPreviewView.setTranslationLoading(true);

            richPreviewView = new RichMessageLayout.PreviewView(context, currentAccount, resourcesProvider);
            richPreviewView.setPadding(dp(22), dp(12), dp(22), dp(6));
        }

        listView = new RecyclerListView(context) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent ev) {
                if (ev.getAction() == MotionEvent.ACTION_DOWN && ev.getY() < getSheetTop() - getTop()) {
                    dismiss();
                    return true;
                }
                return super.dispatchTouchEvent(ev);
            }

            @Override
            protected boolean onRequestFocusInDescendants(int direction, Rect previouslyFocusedRect) {
                return true;
            }

            @Override
            public void requestChildFocus(View child, View focused) {}
        };
        listView.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        listView.setPadding(0, AndroidUtilities.statusBarHeight + dp(78), 0, dp(16));
        listView.setClipToPadding(true);
        listView.setLayoutManager(layoutManager = new LinearLayoutManager(context));
        listView.setAdapter(adapter = new PaddedAdapter(context, reqRichMessage != null ? richLoadingPreviewView : loadingTextView));
        listView.setOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                containerView.invalidate();
            }

            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    sheetTopNotAnimate = false;
                }
                if ((newState == RecyclerView.SCROLL_STATE_IDLE || newState == RecyclerView.SCROLL_STATE_SETTLING) && getSheetTop(false) > 0 && getSheetTop(false) < dp(64 + 32) && listView.canScrollVertically(1) && hasEnoughHeight()) {
                    sheetTopNotAnimate = true;
                    listView.smoothScrollBy(0, (int) getSheetTop(false));
                }
            }
        });
        DefaultItemAnimator itemAnimator = new DefaultItemAnimator() {
            @Override
            protected void onChangeAnimationUpdate(RecyclerView.ViewHolder holder) {
                containerView.invalidate();
            }

            @Override
            protected void onMoveAnimationUpdate(RecyclerView.ViewHolder holder) {
                containerView.invalidate();
            }
        };
        itemAnimator.setDurations(180);
        itemAnimator.setInterpolator(new LinearInterpolator());
        listView.setItemAnimator(itemAnimator);
        containerView.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        textSelectionHelper = new TextSelectionHelper.ArticleTextSelectionHelper();
        textSelectionHelper.setParentView(listView);
        textSelectionHelper.layoutManager = layoutManager;
        textSelectionOverlay = textSelectionHelper.getOverlayView(context);
        AndroidUtilities.removeFromParent(textSelectionOverlay);
        containerView.addView(textSelectionOverlay, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL));
        if (richPreviewView != null) {
            richPreviewView.setTextSelectionHelper(textSelectionHelper);
        }

        headerView = new HeaderView(context);
        containerView.addView(headerView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 78, Gravity.TOP | Gravity.FILL_HORIZONTAL));

        refreshProviderDropdown();
    }

    /** A text-only header link, using the same click target for preview and live translation. */
    public static void setHeaderLink(TextView view, String prefix, String value, int color, Runnable action) {
        SpannableStringBuilder label = new SpannableStringBuilder(prefix == null ? "" : prefix);
        int start = label.length();
        label.append(value == null ? "" : value);
        if (action != null && label.length() > start) {
            label.setSpan(new ClickableSpan() {
                @Override public void onClick(View widget) { action.run(); }
                @Override public void updateDrawState(TextPaint paint) {
                    paint.setColor(color);
                    paint.setUnderlineText(false);
                }
            }, start, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            view.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
            view.setHighlightColor(Theme.multAlpha(color, .16f));
        } else {
            view.setMovementMethod(null);
            view.setClickable(false);
            view.setLongClickable(false);
        }
        view.setText(label);
    }

    public static void setProviderHeader(TextView view, String providerName, Theme.ResourcesProvider resources, Runnable action) {
        String prefix = "ru".equals(org.telegram.messenger.OriGramSettingsStrings.language()) ? "Перевод от " : "Translation by ";
        setHeaderLink(view, prefix, providerName, Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, resources), action);
    }

    /** Header choices use the scrollable language-popup surface without a full-width button. */
    public static void openHeaderChoices(View anchor, Theme.ResourcesProvider resources, String[] choices,
                                         java.util.function.IntPredicate selected, java.util.function.IntConsumer choose) {
        if (choices.length == 0 || !anchor.isAttachedToWindow()) return;
        Context context = anchor.getContext();
        Rect visible = new Rect();
        anchor.getWindowVisibleDisplayFrame(visible);
        final int maxHeight = Math.max(dp(80), Math.min(dp(320), visible.height() / 2));
        ActionBarPopupWindow.ActionBarPopupWindowLayout layout = new ActionBarPopupWindow.ActionBarPopupWindowLayout(context, resources) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST));
            }
        };
        ActionBarPopupWindow window = new ActionBarPopupWindow(layout, LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT);
        for (int i = 0; i < choices.length; i++) {
            final int index = i;
            ActionBarMenuSubItem row = new ActionBarMenuSubItem(context, 2, i == 0, i == choices.length - 1, resources);
            row.setText(choices[i]);
            row.setChecked(selected.test(i));
            row.setMinimumWidth(dp(190));
            row.setOnClickListener(v -> {
                window.dismiss();
                choose.accept(index);
            });
            layout.addView(row);
        }
        window.setPauseNotifications(true);
        window.setDismissAnimationDuration(220);
        window.setOutsideTouchable(true);
        window.setClippingEnabled(true);
        window.setAnimationStyle(R.style.PopupContextAnimation);
        window.setFocusable(true);
        layout.measure(View.MeasureSpec.makeMeasureSpec(Math.max(dp(190), visible.width()), View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(maxHeight, View.MeasureSpec.AT_MOST));
        int[] location = new int[2];
        anchor.getLocationOnScreen(location);
        int width = layout.getMeasuredWidth(), height = layout.getMeasuredHeight();
        int x = Math.max(visible.left, Math.min(visible.right - width, location[0] + (anchor.getWidth() - width) / 2));
        int below = location[1] + anchor.getHeight();
        int y = below + height <= visible.bottom ? below : Math.max(visible.top, location[1] - height);
        window.showAtLocation(anchor, Gravity.TOP | Gravity.LEFT, x, y);
    }

    private boolean nativeOnly() {
        return oriGramProtectedText || reqRichMessage != null || reqSum || TextUtils.isEmpty(reqText);
    }

    private int providerForDisplay() {
        return nativeOnly() ? SharedConfig.TRANSLATE_TELEGRAM : oriGramEffectiveProvider();
    }

    private void refreshProviderDropdown() {
        if (headerView == null) return;
        int[] all = {SharedConfig.TRANSLATE_TELEGRAM, SharedConfig.TRANSLATE_GOOGLE,
                SharedConfig.TRANSLATE_YANDEX, SharedConfig.TRANSLATE_MICROSOFT, SharedConfig.TRANSLATE_DEEPL};
        ArrayList<Integer> available = new ArrayList<>();
        int current = providerForDisplay();
        for (int id : all) {
            if (id == current || !nativeOnly() && (id == SharedConfig.TRANSLATE_TELEGRAM ||
                    (OriGramTranslationLanguages.supports(id, toLanguage) &&
                     (TextUtils.isEmpty(fromLanguage) || "und".equals(fromLanguage) ||
                      OriGramTranslationLanguages.supports(id, fromLanguage))))) available.add(id);
        }
        providerChoices = new int[available.size()];
        String[] names = new String[available.size()];
        for (int i = 0; i < names.length; i++) {
            providerChoices[i] = available.get(i);
            names[i] = OriGramTranslationEngine.name(providerChoices[i]);
        }
        providerNames = names;
        final boolean selectable = !nativeOnly() && available.size() > 1;
        setProviderHeader(headerView.titleTextView, OriGramTranslationEngine.name(current), resourcesProvider,
                selectable ? () -> openHeaderChoices(headerView.titleTextView, resourcesProvider, providerNames,
                        i -> i < providerChoices.length && providerChoices[i] == providerForDisplay(), this::switchProvider) : null);
    }

    private void switchProvider(int index) {
        if (isDismissed() || nativeOnly() || index < 0 || index >= providerChoices.length) return;
        int provider = providerChoices[index];
        if (provider == oriGramEffectiveProvider()) return;
        prevToLanguage = toLanguage;
        oriGramProviderOverride = provider;
        refreshProviderDropdown();
        adapter.updateMainView(loadingTextView);
        translate();
    }

    private void markTranslationSuccess() {
        firstTranslation = false;
        lastSuccessfulProviderOverride = oriGramProviderOverride;
        refreshProviderDropdown();
    }

    private void restoreTranslationSelection() {
        oriGramProviderOverride = lastSuccessfulProviderOverride;
        if (!TextUtils.isEmpty(prevToLanguage)) toLanguage = prevToLanguage;
        headerView.toLanguageTextView.setText(languageName(toLanguage));
        refreshProviderDropdown();
    }

    private boolean hasEnoughHeight() {
        float height = 0;
        for (int i = 0; i < listView.getChildCount(); ++i) {
            View child = listView.getChildAt(i);
            if (listView.getChildAdapterPosition(child) == 1)
                height += child.getHeight();
        }
        return height >= listView.getHeight() - listView.getPaddingTop() - listView.getPaddingBottom();
    }

    public void translate() {
        cancelOriGramTranslation();
        final int generation = translationGeneration;
        if (reqId != null) {
            ConnectionsManager.getInstance(currentAccount).cancelRequest(reqId, true);
            reqId = null;
        }

        final int provider = oriGramEffectiveProvider();
        // Keep protected text, rich articles and summarization on Telegram's native path.
        if (OriGramTranslationEngine.external(provider) && !nativeOnly()) {
            translateOriGram(provider);
            return;
        }

        final String method = MessagesController.getInstance(currentAccount).config.translationsManualEnabled.get();
        if (oriGramProviderOverride == 0 && !nativeOnly() && "alternative".equalsIgnoreCase(method)
                && SharedConfig.MessageOption.GOOGLE_FALLBACK.enabled()) {
            translateAlt();
            return;
        }

        String lang = toLanguage;
        if (lang != null) {
            lang = lang.split("_")[0];
        }
        if ("nb".equals(lang)) {
            lang = "no";
        }

        if (reqRichMessage != null && reqPeer != null) {
            TLRPC.TL_messages_translateRichMessage req = new TLRPC.TL_messages_translateRichMessage();
            req.flags |= 1;
            req.peer = reqPeer;
            req.id.add(reqMessageId);
            req.to_lang = normalizeLanguage(lang);
            reqId = ConnectionsManager.getInstance(currentAccount).sendRequest(req, (res, err) -> {
                AndroidUtilities.runOnUIThread(() -> {
                    if (generation != translationGeneration || isDismissed()) return;
                    reqId = null;
                    if (res instanceof TLRPC.TL_messages_translatedRichMessage &&
                        !((TLRPC.TL_messages_translatedRichMessage) res).result.isEmpty() &&
                        ((TLRPC.TL_messages_translatedRichMessage) res).result.get(0) != null
                    ) {
                        markTranslationSuccess();
                        final TL_iv.RichMessage rich = ((TLRPC.TL_messages_translatedRichMessage) res).result.get(0);
                        if (richPreviewView != null) {
                            richPreviewView.set(rich);
                            adapter.updateMainView(richPreviewView);
                        }
                    } else if (firstTranslation) {
                        dismiss();
                        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.showBulletin, Bulletin.TYPE_ERROR, LocaleController.getString(R.string.TranslationFailedAlert2));
                    } else {
                        BulletinFactory.of((FrameLayout) containerView, resourcesProvider).createErrorBulletin(LocaleController.getString(R.string.TranslationFailedAlert2)).show();
                        restoreTranslationSelection();
                    }
                });
            });
            return;
        }

        TLRPC.TL_textWithEntities textWithEntities = new TLRPC.TL_textWithEntities();
        textWithEntities.text = reqText == null ? "" : reqText.toString();
        if (reqMessageEntities != null) {
            textWithEntities.entities = reqMessageEntities;
        }

        if (reqSum && reqPeer != null) {
            TLRPC.TL_messages_summarizeText req = new TLRPC.TL_messages_summarizeText();
            req.flags |= 1;
            req.peer = reqPeer;
            req.id = reqMessageId;
            req.to_lang = normalizeLanguage(lang);
            reqId = ConnectionsManager.getInstance(currentAccount).sendRequestTyped(req, AndroidUtilities::runOnUIThread, (res, err) -> {
                if (generation != translationGeneration || isDismissed()) return;
                reqId = null;
                if (err != null && "TRANSLATIONS_DISABLED_ALT".equalsIgnoreCase(err.text)) {
                    translateAlt();
                } else if (res != null) {
                    markTranslationSuccess();
                    TLRPC.TL_textWithEntities text = preprocess(textWithEntities, res);
                    CharSequence translated = SpannableStringBuilder.valueOf(text.text);
                    MessageObject.addEntitiesToText(translated, text.entities, false, true, false, false);
                    translated = preprocessText(translated);
                    textView.setText(translated);
                    adapter.updateMainView(textViewContainer);
                } else if (firstTranslation) {
                    dismiss();
                    NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.showBulletin, Bulletin.TYPE_ERROR, LocaleController.getString(R.string.TranslationFailedAlert2));
                } else {
                    BulletinFactory.of((FrameLayout) containerView, resourcesProvider).createErrorBulletin(LocaleController.getString(R.string.TranslationFailedAlert2)).show();
                    restoreTranslationSelection();
                    adapter.updateMainView(textViewContainer);
                }
            });
            return;
        }

        TLRPC.TL_messages_translateText req = new TLRPC.TL_messages_translateText();
        if (reqPeer != null) {
            req.flags |= 1;
            req.peer = reqPeer;
            req.id.add(reqMessageId);
        } else {
            req.flags |= 2;
            req.text.add(textWithEntities);
        }
//        if (fromLanguage != null && !"und".equals(fromLanguage)) {
//            req.flags |= 4;
//            req.from_lang = fromLanguage;
//        }
        req.to_lang = normalizeLanguage(lang);
        reqId = ConnectionsManager.getInstance(currentAccount).sendRequest(req, (res, err) -> {
            AndroidUtilities.runOnUIThread(() -> {
                if (generation != translationGeneration || isDismissed()) return;
                reqId = null;
                if (err != null && "TRANSLATIONS_DISABLED_ALT".equalsIgnoreCase(err.text)) {
                    translateAlt();
                } else if (res instanceof TLRPC.TL_messages_translateResult &&
                    !((TLRPC.TL_messages_translateResult) res).result.isEmpty() &&
                    ((TLRPC.TL_messages_translateResult) res).result.get(0) != null &&
                    ((TLRPC.TL_messages_translateResult) res).result.get(0).text != null
                ) {
                    markTranslationSuccess();
                    TLRPC.TL_textWithEntities text = preprocess(textWithEntities, ((TLRPC.TL_messages_translateResult) res).result.get(0));
                    CharSequence translated = SpannableStringBuilder.valueOf(text.text);
                    MessageObject.addEntitiesToText(translated, text.entities, false, true, false, false);
                    translated = preprocessText(translated);
                    textView.setText(translated);
                    adapter.updateMainView(textViewContainer);
                } else if (firstTranslation) {
                    dismiss();
                    NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.showBulletin, Bulletin.TYPE_ERROR, LocaleController.getString(R.string.TranslationFailedAlert2));
                } else {
                    BulletinFactory.of((FrameLayout) containerView, resourcesProvider).createErrorBulletin(LocaleController.getString(R.string.TranslationFailedAlert2)).show();
                    restoreTranslationSelection();
                    adapter.updateMainView(textViewContainer);
                }
            });
        });
    }

    private void cancelOriGramTranslation() {
        translationGeneration++;
        if (oriGramTranslationTimeout != null) AndroidUtilities.cancelRunOnUIThread(oriGramTranslationTimeout);
        oriGramTranslationTimeout = null;
        if (oriGramTranslationSignal != null) oriGramTranslationSignal.cancel();
        oriGramTranslationSignal = null;
    }

    private void translateOriGram(int provider) {
        final android.os.CancellationSignal signal = new android.os.CancellationSignal();
        oriGramTranslationSignal = signal;
        final String target = normalizeLanguage(toLanguage);
        final Utilities.Callback<TLRPC.TL_textWithEntities> done = value -> {
            if (signal.isCanceled() || oriGramTranslationSignal != signal || isDismissed()) return;
            cancelOriGramTranslation();
            if (value != null && !TextUtils.isEmpty(value.text)) {
                markTranslationSuccess();
                CharSequence translated = SpannableStringBuilder.valueOf(value.text);
                MessageObject.addEntitiesToText(translated, value.entities, false, true, false, false);
                textView.setText(preprocessText(translated));
                adapter.updateMainView(textViewContainer);
            } else {
                showTranslationFailure(R.string.TranslationFailedAlert2);
            }
        };
        oriGramTranslationTimeout = () -> done.run(null);
        AndroidUtilities.runOnUIThread(oriGramTranslationTimeout, 20000);
        OriGramTranslationMarkup.translate(currentAccount, provider, reqText == null ? "" : reqText.toString(), reqMessageEntities, fromLanguage, target, signal, done);
    }

    private void translateAlt() {
        if (oriGramProtectedText || reqRichMessage != null || reqSum
                || !SharedConfig.MessageOption.GOOGLE_FALLBACK.enabled()) {
            showTranslationFailure(R.string.TranslationFailedAlert2);
            return;
        }
        // Keep the plain-text fallback independent from the selected provider.
        final android.os.CancellationSignal signal = new android.os.CancellationSignal();
        oriGramTranslationSignal = signal;
        oriGramTranslationTimeout = () -> {
            if (signal != oriGramTranslationSignal) return;
            cancelOriGramTranslation();
            showTranslationFailure(R.string.TranslationFailedAlert2);
        };
        AndroidUtilities.runOnUIThread(oriGramTranslationTimeout, 20000);
        OriGramTranslationEngine.translateDetailed(currentAccount, SharedConfig.TRANSLATE_GOOGLE,
                reqText == null ? "" : reqText.toString(), fromLanguage, normalizeLanguage(toLanguage), signal,
                (value, failure) -> {
                    if (signal != oriGramTranslationSignal || isDismissed()) return;
                    cancelOriGramTranslation();
                    if (TextUtils.isEmpty(value)) {
                        showTranslationFailure("HTTP 429".equals(failure) || "paused".equals(failure)
                                ? R.string.TranslationFailedAlert1 : R.string.TranslationFailedAlert2);
                        return;
                    }
                    markTranslationSuccess();
                    textView.setText(preprocessText(value));
                    adapter.updateMainView(textViewContainer);
                });
    }

    private void showTranslationFailure(int error) {
        if (isDismissed()) return;
        if (firstTranslation) {
            dismiss();
            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.showBulletin, Bulletin.TYPE_ERROR, LocaleController.getString(error));
        } else {
            BulletinFactory.of((FrameLayout) containerView, resourcesProvider).createErrorBulletin(LocaleController.getString(error)).show();
            restoreTranslationSelection();
            adapter.updateMainView(textViewContainer);
        }
    }

    private static boolean validRange(TLRPC.MessageEntity entity, String text) {
        return entity != null && entity.offset >= 0 && entity.length > 0 && entity.offset <= text.length() - entity.length;
    }

    public static TLRPC.TL_textWithEntities preprocess(TLRPC.TL_textWithEntities source, TLRPC.TL_textWithEntities received) {
        if (received == null || received.text == null) {
            return null;
        }
        if (received.entities == null) received.entities = new ArrayList<>();
        received.entities.removeIf(entity -> !validRange(entity, received.text));
        for (int i = 0; i < received.entities.size(); ++i) {
            TLRPC.MessageEntity entity = received.entities.get(i);
            if (entity instanceof TLRPC.TL_messageEntityTextUrl) {
                if (entity.url == null) {
                    continue;
                }
                String text = received.text.substring(entity.offset, entity.offset + entity.length);
                if (TextUtils.equals(text, entity.url)) {
                    TLRPC.TL_messageEntityUrl newEntity = new TLRPC.TL_messageEntityUrl();
                    newEntity.offset = entity.offset;
                    newEntity.length = entity.length;
                    received.entities.set(i, newEntity);
                } else if (
                    entity.url.startsWith("https://t.me/") &&
                    text.startsWith("@") &&
                    TextUtils.equals(text.substring(1), entity.url.substring(13))
                ) {
                    TLRPC.TL_messageEntityMention newEntity = new TLRPC.TL_messageEntityMention();
                    newEntity.offset = entity.offset;
                    newEntity.length = entity.length;
                    received.entities.set(i, newEntity);
                }
            } else if (entity instanceof TLRPC.TL_messageEntityPre) {
                if (source != null && source.entities != null && i < source.entities.size() && source.entities.get(i) instanceof TLRPC.TL_messageEntityPre) {
                    entity.language = source.entities.get(i).language;
                }
            }
        }
        if (source != null && source.text != null && source.entities != null && !source.entities.isEmpty()) {
            HashMap<String, ArrayList<Emoji.EmojiSpanRange>> srcIndexes = groupEmojiRanges(source.text);
            HashMap<String, ArrayList<Emoji.EmojiSpanRange>> destIndexes = groupEmojiRanges(received.text);

            for (int i = 0; i < source.entities.size(); ++i) {
                TLRPC.MessageEntity entity = source.entities.get(i);
                if (entity instanceof TLRPC.TL_messageEntityCustomEmoji && validRange(entity, source.text)) {
                    String code = source.text.substring(entity.offset, entity.offset + entity.length);
                    if (TextUtils.isEmpty(code)) {
                        continue;
                    }
                    ArrayList<Emoji.EmojiSpanRange> srcRanges = srcIndexes.get(code);
                    ArrayList<Emoji.EmojiSpanRange> destRanges = destIndexes.get(code);
                    if (srcRanges == null || destRanges == null) {
                        continue;
                    }
                    int srcIndex = -1;
                    for (int j = 0; j < srcRanges.size(); ++j) {
                        Emoji.EmojiSpanRange range = srcRanges.get(j);
                        if (range.start == entity.offset && range.end == entity.offset + entity.length) {
                            srcIndex = j;
                            break;
                        }
                    }
                    if (srcIndex < 0 || srcIndex >= destRanges.size()) {
                        continue;
                    }
                    Emoji.EmojiSpanRange destRange = destRanges.get(srcIndex);
                    if (destRange == null) {
                        continue;
                    }

                    boolean alreadyContainsOne = false;
                    for (int j = 0; j < received.entities.size(); ++j) {
                        TLRPC.MessageEntity destEntity = received.entities.get(j);
                        if (
                            destEntity instanceof TLRPC.TL_messageEntityCustomEmoji &&
                            AndroidUtilities.intersect1d(destRange.start, destRange.end, destEntity.offset, destEntity.offset + destEntity.length)
                        ) {
                            alreadyContainsOne = true;
                            break;
                        }
                    }
                    if (alreadyContainsOne) {
                        continue;
                    }

                    TLRPC.TL_messageEntityCustomEmoji newEntity = new TLRPC.TL_messageEntityCustomEmoji();
                    newEntity.document_id = ((TLRPC.TL_messageEntityCustomEmoji) entity).document_id;
                    newEntity.document = ((TLRPC.TL_messageEntityCustomEmoji) entity).document;
                    newEntity.offset = destRange.start;
                    newEntity.length = destRange.end - destRange.start;
                    received.entities.add(newEntity);
                }
            }
        }
        return received;
    }

    private static HashMap<String, ArrayList<Emoji.EmojiSpanRange>> groupEmojiRanges(CharSequence text) {
        HashMap<String, ArrayList<Emoji.EmojiSpanRange>> result = new HashMap<>();
        if (text == null) {
            return result;
        }
        ArrayList<Emoji.EmojiSpanRange> ranges = Emoji.parseEmojis(text);
        if (ranges == null) {
            return result;
        }
        String string = text.toString();
        for (int i = 0; i < ranges.size(); ++i) {
            Emoji.EmojiSpanRange range = ranges.get(i);
            if (range == null || range.code == null) {
                continue;
            }
            String code = string.substring(range.start, range.end);
            ArrayList<Emoji.EmojiSpanRange> codeRanges = result.get(code);
            if (codeRanges == null) {
                result.put(code, codeRanges = new ArrayList<>());
            }
            codeRanges.add(range);
        }
        return result;
    }

    public static ArrayList<TLRPC.TL_textWithEntities> preprocess(ArrayList<TLRPC.TL_textWithEntities> received) {
        if (received == null) {
            return null;
        }
        for (int i = 0; i < received.size(); ++i) {
            received.set(i, preprocess(null, received.get(i)));
        }
        return received;
    }

    private CharSequence preprocessText(CharSequence text) {
        Spannable spannable = new SpannableStringBuilder(text);
        URLSpan[] urlSpans;
        if (onLinkPress != null || fragment != null) {
            urlSpans = spannable.getSpans(0, spannable.length(), URLSpan.class);
            for (int i = 0; i < urlSpans.length; ++i) {
                URLSpan urlSpan = urlSpans[i];
                int start = spannable.getSpanStart(urlSpan),
                        end = spannable.getSpanEnd(urlSpan);
                if (start == -1 || end == -1) {
                    continue;
                }
                spannable.removeSpan(urlSpan);
                spannable.setSpan(
                    new ClickableSpan() {
                        @Override
                        public void onClick(@NonNull View view) {
                            if (onLinkPress != null) {
                                if (onLinkPress.run(urlSpan)) {
                                    dismiss();
                                }
                            } else if (fragment != null) {
                                AlertsCreator.showOpenUrlAlert(fragment, urlSpan.getURL(), false, false);
                            }
                        }

                        @Override
                        public void updateDrawState(@NonNull TextPaint ds) {
                            int alpha = Math.min(ds.getAlpha(), ds.getColor() >> 24 & 0xff);
                            if (!(urlSpan instanceof URLSpanNoUnderline)) {
                                ds.setUnderlineText(true);
                            }
                            ds.setColor(Theme.getColor(Theme.key_dialogTextLink));
                            ds.setAlpha(alpha);
                        }
                    },
                    start, end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                );
            }
        }
        return Emoji.replaceEmoji(spannable, textView.getPaint().getFontMetricsInt(), true);
    }

    @Override
    public void dismissInternal() {
        cancelOriGramTranslation();
        if (reqId != null) {
            ConnectionsManager.getInstance(currentAccount).cancelRequest(reqId, true);
            reqId = null;
        }
        super.dismissInternal();
    }

    public void setFragment(BaseFragment fragment) {
        this.fragment = fragment;
    }

    public void setOnLinkPress(Utilities.CallbackReturn<URLSpan, Boolean> onLinkPress) {
        this.onLinkPress = onLinkPress;
    }

    public void setNoforwards(boolean noforwards) {
        oriGramProtectedText = noforwards;
        refreshProviderDropdown();
        if (textView != null) {
            textView.setTextIsSelectable(!noforwards);
        }
        if (noforwards) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            AndroidUtilities.logFlagSecure();
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
            AndroidUtilities.logFlagSecure();
        }
    }

    @Override
    protected boolean canDismissWithSwipe() {
        return listView == null || !listView.canScrollVertically(-1);
    }

    private class LoadingTextView extends TextView {

        private final LinkPath path = new LinkPath(true);
        private final LoadingDrawable loadingDrawable = new LoadingDrawable();

        public LoadingTextView(Context context) {
            super(context);
            loadingDrawable.usePath(path);
            loadingDrawable.setSpeed(.65f);
            loadingDrawable.setRadiiDp(4);
            setBackground(loadingDrawable);
        }

        @Override
        public void setTextColor(int color) {
            super.setTextColor(Theme.multAlpha(color, .2f));
            loadingDrawable.setColors(
                Theme.multAlpha(color, 0.03f),
                Theme.multAlpha(color, 0.175f),
                Theme.multAlpha(color, 0.2f),
                Theme.multAlpha(color, 0.45f)
            );
        }

        private void updateDrawable() {
            if (path == null || loadingDrawable == null) {
                return;
            }

            path.rewind();
            if (getLayout() != null && getLayout().getText() != null) {
                path.setCurrentLayout(getLayout(), 0, getPaddingLeft(), getPaddingTop());
                getLayout().getSelectionPath(0, getLayout().getText().length(), path);
            }
            loadingDrawable.updateBounds();
        }

        @Override
        public void setText(CharSequence text, BufferType type) {
            super.setText(text, type);
            updateDrawable();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            updateDrawable();
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            loadingDrawable.reset();
        }
    }

    private static class PaddedAdapter extends RecyclerListView.Adapter {

        private Context mContext;
        private View mMainView;

        public PaddedAdapter(Context context, View mainView) {
            mContext = context;
            mMainView = mainView;
        }

        private int mainViewType = 1;

        public void updateMainView(View newMainView) {
            if (mMainView == newMainView) {
                return;
            }
            mainViewType++;
            mMainView = newMainView;
            notifyItemChanged(1);
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (viewType == 0) {
                return new RecyclerListView.Holder(new View(mContext) {
                    @Override
                    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                        super.onMeasure(
                            MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY),
                            MeasureSpec.makeMeasureSpec((int) (AndroidUtilities.displaySize.y * .4f), MeasureSpec.EXACTLY)
                        );
                    }
                });
            } else {
                return new RecyclerListView.Holder(mMainView);
            }
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {}

        @Override
        public int getItemViewType(int position) {
            if (position == 0) {
                return 0;
            } else {
                return mainViewType;
            }
        }

        @Override
        public int getItemCount() {
            return 2;
        }
    }

    private AnimatedFloat sheetTopAnimated;
    private float getSheetTop() {
        return getSheetTop(true);
    }
    private float getSheetTop(boolean animated) {
        float top = listView.getTop();
        if (listView.getChildCount() >= 1) {
            top += Math.max(0, listView.getChildAt(listView.getChildCount() - 1).getTop());
        }
        top = Math.max(0, top - dp(78));
        if (animated && sheetTopAnimated != null) {
            if (!listView.scrollingByUser && !sheetTopNotAnimate) {
                top = sheetTopAnimated.set(top);
            } else {
                sheetTopAnimated.set(top, true);
            }
        }
        return top;
    }

    private class HeaderView extends FrameLayout {

        private ImageView backButton;
        private TextView titleTextView;
        private LinearLayout subtitleView;
        private TextView fromLanguageTextView;
        private ImageView arrowView;
        private AnimatedTextView toLanguageTextView;

        private View backgroundView;

        private View shadow;

        public HeaderView(Context context) {
            super(context);

            backgroundView = new View(context);
            ThemeBind.backgroundColor(backgroundView, Theme.key_dialogBackground, TranslateAlert2.this.resourcesProvider);
            addView(backgroundView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 56, Gravity.TOP | Gravity.FILL_HORIZONTAL, 0, 16, 0, 0));
            View handle = new View(context) {
                private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas canvas) {
                    paint.setColor(Theme.multAlpha(getThemedColor(Theme.key_dialogTextGray2), .55f));
                    canvas.drawRoundRect(getWidth() / 2f - dp(16), dp(5), getWidth() / 2f + dp(16), dp(9), dp(2), dp(2), paint);
                }
            };
            handle.setContentDescription(LocaleController.getString(R.string.Close));
            handle.setOnClickListener(v -> dismiss());
            addView(handle, LayoutHelper.createFrame(-1, 18, Gravity.TOP));

            backButton = new ImageView(context);
            backButton.setScaleType(ImageView.ScaleType.CENTER);
            backButton.setImageResource(R.drawable.ic_ab_back);
            ThemeBind.colorFilter(backButton, Theme.key_dialogTextBlack, TranslateAlert2.this.resourcesProvider, PorterDuff.Mode.MULTIPLY);
            ThemeBind.selectorBackground(backButton, Theme.createSelectorDrawable(getThemedColor(Theme.key_listSelector)), null, ThemeBind.of(Theme.key_listSelector), TranslateAlert2.this.resourcesProvider);
            backButton.setAlpha(0f);
            backButton.setOnClickListener(e -> dismiss());
            addView(backButton, LayoutHelper.createFrame(54, 54, Gravity.TOP, 1, 1, 1, 1));

            titleTextView = new TextView(context) {
                @Override
                protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                    if (LocaleController.isRTL) {
                        titleTextView.setPivotX(getMeasuredWidth());
                    }
                }
            };
            ThemeBind.textColor(titleTextView, Theme.key_dialogTextBlack, TranslateAlert2.this.resourcesProvider);
            titleTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
            titleTextView.setTypeface(AndroidUtilities.bold());
            titleTextView.setText(LocaleController.getString(R.string.AutomaticTranslation));
            titleTextView.setGravity(Gravity.CENTER);
            titleTextView.setPivotY(0);
            addView(titleTextView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.FILL_HORIZONTAL, 22, 20, 22, 0));

            subtitleView = new LinearLayout(context) {
                @Override
                protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                    if (LocaleController.isRTL) {
                        subtitleView.setPivotX(getMeasuredWidth());
                    }
                }
            };
            subtitleView.setGravity(Gravity.CENTER);
            subtitleView.setPivotX(0);
            subtitleView.setPivotY(0);
            if (!TextUtils.isEmpty(fromLanguage) && !"und".equals(fromLanguage)) {
                fromLanguageTextView = new TextView(context);
                fromLanguageTextView.setLines(1);
                ThemeBind.textColor(fromLanguageTextView, Theme.key_player_actionBarSubtitle, TranslateAlert2.this.resourcesProvider);
                fromLanguageTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
                fromLanguageTextView.setText(capitalFirst(languageName(fromLanguage)));
                fromLanguageTextView.setPadding(0, dp(2), 0, dp(2));
            }

            arrowView = new ImageView(context);
            arrowView.setImageResource(R.drawable.search_arrow);
            ThemeBind.colorFilter(arrowView, Theme.key_player_actionBarSubtitle, TranslateAlert2.this.resourcesProvider, PorterDuff.Mode.MULTIPLY);
            if (LocaleController.isRTL) {
                arrowView.setScaleX(-1f);
            }

            toLanguageTextView = new AnimatedTextView(context) {
                private Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                private LinkSpanDrawable.LinkCollector links = new LinkSpanDrawable.LinkCollector();

                @Override
                protected void onDraw(Canvas canvas) {
                    if (LocaleController.isRTL) {
                        AndroidUtilities.rectTmp.set(getWidth() - width(), (getHeight() - dp(18)) / 2f, getWidth(), (getHeight() + dp(18)) / 2f);
                    } else {
                        AndroidUtilities.rectTmp.set(0, (getHeight() - dp(18)) / 2f, width(), (getHeight() + dp(18)) / 2f);
                    }
                    bgPaint.setColor(Theme.multAlpha(getThemedColor(Theme.key_player_actionBarSubtitle), .1175f));
                    canvas.drawRoundRect(AndroidUtilities.rectTmp, dp(4), dp(4), bgPaint);
                    if (links.draw(canvas)) {
                        invalidate();
                    }

                    super.onDraw(canvas);
                }

                @Override
                public boolean onTouchEvent(MotionEvent event) {
                    if (event.getAction() == MotionEvent.ACTION_DOWN) {
                        LinkSpanDrawable link = new LinkSpanDrawable(null, resourcesProvider, event.getX(), event.getY());
                        link.setColor(Theme.multAlpha(getThemedColor(Theme.key_player_actionBarSubtitle), .1175f));
                        LinkPath path = link.obtainNewPath();
                        if (LocaleController.isRTL) {
                            AndroidUtilities.rectTmp.set(getWidth() - width(), (getHeight() - dp(18)) / 2f, getWidth(), (getHeight() + dp(18)) / 2f);
                        } else {
                            AndroidUtilities.rectTmp.set(0, (getHeight() - dp(18)) / 2f, width(), (getHeight() + dp(18)) / 2f);
                        }
                        path.addRect(AndroidUtilities.rectTmp, Path.Direction.CW);
                        links.addLink(link);
                        invalidate();
                        return true;
                    } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                        if (event.getAction() == MotionEvent.ACTION_UP) {
                            performClick();
                        }
                        links.clear();
                        invalidate();
                    }
                    return super.onTouchEvent(event);
                }
            };
            if (LocaleController.isRTL) {
                toLanguageTextView.setGravity(Gravity.RIGHT);
            }
            toLanguageTextView.setAnimationProperties(.25f, 0, 350, CubicBezierInterpolator.EASE_OUT_QUINT);
            ThemeBind.textColor(toLanguageTextView, Theme.key_player_actionBarSubtitle, TranslateAlert2.this.resourcesProvider);
            toLanguageTextView.setTextSize(dp(14));
            toLanguageTextView.setText(capitalFirst(languageName(toLanguage)));
            toLanguageTextView.setPadding(dp(4), dp(2), dp(4), dp(2));
            toLanguageTextView.setOnClickListener(e -> openLanguagesSelect());

            if (LocaleController.isRTL) {
                subtitleView.addView(toLanguageTextView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL, 0, 0, fromLanguageTextView != null ? 3 : 0, 0));
                if (fromLanguageTextView != null) {
                    subtitleView.addView(arrowView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL, 0, 1, 0, 0));
                    subtitleView.addView(fromLanguageTextView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL, 4, 0, 0, 0));
                }
            } else {
                if (fromLanguageTextView != null) {
                    subtitleView.addView(fromLanguageTextView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL, 0, 0, 4, 0));
                    subtitleView.addView(arrowView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL, 0, 1, 0, 0));
                }
                subtitleView.addView(toLanguageTextView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL, fromLanguageTextView != null ? 3 : 0, 0, 0, 0));
            }

            addView(subtitleView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.FILL_HORIZONTAL, 22, 43, 22, 0));

            shadow = new View(context);
            ThemeBind.backgroundColor(shadow, Theme.key_dialogShadowLine, TranslateAlert2.this.resourcesProvider);
            shadow.setAlpha(0);
            addView(shadow, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, AndroidUtilities.getShadowHeight() / dpf2(1), Gravity.TOP | Gravity.FILL_HORIZONTAL, 0, 56, 0, 0));
        }

        public void openLanguagesSelect() {
            ActionBarPopupWindow.ActionBarPopupWindowLayout layout = new ActionBarPopupWindow.ActionBarPopupWindowLayout(getContext()) {
                @Override
                protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                    super.onMeasure(widthMeasureSpec,
                        MeasureSpec.makeMeasureSpec(Math.min((int) (AndroidUtilities.displaySize.y * .33f), MeasureSpec.getSize(heightMeasureSpec)), MeasureSpec.EXACTLY)
                    );
                }
            };

            Drawable shadowDrawable2 = ContextCompat.getDrawable(getContext(), R.drawable.popup_fixed_alert).mutate();
            ThemeBind.drawableColorFilter(this, shadowDrawable2, Theme.key_actionBarDefaultSubmenuBackground, TranslateAlert2.this.resourcesProvider, PorterDuff.Mode.MULTIPLY);
            layout.setBackground(shadowDrawable2);

            final Runnable[] dismiss = new Runnable[1];

            int provider = oriGramProtectedText || reqRichMessage != null || reqSum
                    ? SharedConfig.TRANSLATE_TELEGRAM : oriGramEffectiveProvider();
            if (OriGramTranslationLanguages.hasKnownCatalog(provider)) {
                ArrayList<TranslateController.Language> choices = OriGramTranslationLanguages.languages(provider);
                choices.removeIf(language -> OriGramTranslationLanguages.sameLanguage(provider, language.code, fromLanguage));
                for (int i = 0; i < choices.size(); i++) {
                    final TranslateController.Language language = choices.get(i);
                    ActionBarMenuSubItem button = new ActionBarMenuSubItem(getContext(), 2, i == 0, i == choices.size() - 1, resourcesProvider);
                    button.setText(language.displayName);
                    button.setChecked(OriGramTranslationLanguages.sameLanguage(provider, toLanguage, language.code));
                    button.setOnClickListener(e -> {
                        if (dismiss[0] != null) dismiss[0].run();
                        if (OriGramTranslationLanguages.sameLanguage(provider, toLanguage, language.code)) return;
                        if (adapter.mMainView == textViewContainer || adapter.mMainView == richPreviewView) prevToLanguage = toLanguage;
                        toLanguage = language.code;
                        toLanguageTextView.setText(language.displayName);
                        adapter.updateMainView(loadingTextView);
                        setToLanguage(toLanguage);
                        refreshProviderDropdown();
                        translate();
                    });
                    layout.addView(button);
                }
            } else {
            List<String> systemAllLanguages = null;
//            if ("system".equals(MessagesController.getInstance(currentAccount).translationsManualEnabled)) {
//                systemAllLanguages = TranslateLanguage.getAllLanguages();
//            }
            ArrayList<LocaleController.LocaleInfo> locales = TranslateController.getLocales();
            boolean first = true;
            for (int i = 0; i < locales.size(); ++i) {
                LocaleController.LocaleInfo localeInfo = locales.get(i);

                if (
                    localeInfo.pluralLangCode.equals(fromLanguage) ||
                    !"remote".equals(localeInfo.pathToFile)
                ) {
                    continue;
                }
                if (
                    !TextUtils.equals(toLanguage, localeInfo.pluralLangCode) &&
                    systemAllLanguages != null && !systemAllLanguages.contains(localeInfo.pluralLangCode)
                ) {
                    continue;
                }

                ActionBarMenuSubItem button = new ActionBarMenuSubItem(getContext(), 2, first, i == locales.size() - 1, resourcesProvider);
                button.setText(capitalFirst(languageName(localeInfo.pluralLangCode)));
                button.setChecked(TextUtils.equals(toLanguage, localeInfo.pluralLangCode));
                button.setOnClickListener(e -> {
                    if (dismiss[0] != null) {
                        dismiss[0].run();
                    }

                    if (TextUtils.equals(toLanguage, localeInfo.pluralLangCode)) {
                        return;
                    }

                    if (adapter.mMainView == textViewContainer || adapter.mMainView == richPreviewView) {
                        prevToLanguage = toLanguage;
                    }
                    toLanguageTextView.setText(capitalFirst(languageName(toLanguage = localeInfo.pluralLangCode)));
                    adapter.updateMainView(reqRichMessage != null ? richLoadingPreviewView : loadingTextView);
                    setToLanguage(toLanguage);
                    refreshProviderDropdown();
                    translate();
                });
                layout.addView(button);

                first = false;
            }

            }

            ActionBarPopupWindow window = new ActionBarPopupWindow(layout, LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT);
            dismiss[0] = () -> window.dismiss();
            window.setPauseNotifications(true);
            window.setDismissAnimationDuration(220);
            window.setOutsideTouchable(true);
            window.setClippingEnabled(true);
            window.setAnimationStyle(R.style.PopupContextAnimation);
            window.setFocusable(true);
            int[] location = new int[2];
            toLanguageTextView.getLocationInWindow(location);
            layout.measure(MeasureSpec.makeMeasureSpec(AndroidUtilities.displaySize.x, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(AndroidUtilities.displaySize.y, MeasureSpec.AT_MOST));
            int height = layout.getMeasuredHeight();
            int y = location[1] > AndroidUtilities.displaySize.y * .9f - height ? location[1] - height + dp(8) : location[1] + toLanguageTextView.getMeasuredHeight() - dp(8);
            window.showAtLocation(containerView, Gravity.TOP | Gravity.LEFT, location[0] - dp(8), y);
        }

        @Override
        public void setTranslationY(float translationY) {
            super.setTranslationY(translationY);

            float t = MathUtils.clamp((translationY - AndroidUtilities.statusBarHeight) / dp(64), 0, 1);
            if (!hasEnoughHeight()) {
                t = 1;
            }
            t = CubicBezierInterpolator.EASE_OUT.getInterpolation(t);

            // Keep the title and language pair centered at every sheet height.
            titleTextView.setScaleX(1f);
            titleTextView.setScaleY(1f);
            titleTextView.setTranslationX(0f);
            titleTextView.setTranslationY(0f);
            subtitleView.setTranslationX(0f);
            subtitleView.setTranslationY(0f);
            backButton.setVisibility(View.GONE);

            shadow.setTranslationY(AndroidUtilities.lerp(0, dpf2(22), t));
            shadow.setAlpha(1f - t);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(
                MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(dp(78), MeasureSpec.EXACTLY)
            );
        }
    }

    private class ContainerView extends FrameLayout implements Theme.Colorable {
        public ContainerView(Context context) {
            super(context);

            bgPaint.setColor(getThemedColor(Theme.key_dialogBackground));
            Theme.applyDefaultShadow(bgPaint);
        }

        private Path bgPath = new Path();
        private Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        @Override
        public boolean dispatchTouchEvent(MotionEvent ev) {
            if (textSelectionHelper != null && textSelectionOverlay != null) {
                if (textSelectionHelper.isInSelectionMode() && textSelectionOverlay.onTouchEvent(ev)) return true;
                if (textSelectionOverlay.checkOnTap(ev)) {
                    MotionEvent cancel = MotionEvent.obtain(ev);
                    try {
                        cancel.setAction(MotionEvent.ACTION_CANCEL);
                        return super.dispatchTouchEvent(cancel);
                    } finally {
                        cancel.recycle();
                    }
                }
            }
            return super.dispatchTouchEvent(ev);
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            float top = getSheetTop();
            final float R = AndroidUtilities.lerp(0, dp(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP), MathUtils.clamp(top / dpf2(24), 0, 1));
            headerView.setTranslationY(Math.max(AndroidUtilities.statusBarHeight, top));
            updateLightStatusBar(top <= AndroidUtilities.statusBarHeight / 2f);

            topBulletinContainer.setTranslationY(-topBulletinContainer.getTop() - topBulletinContainer.getHeight() + getTranslationY() + Math.max(AndroidUtilities.statusBarHeight + dp(56) + topBulletinContainer.getHeight(), top));

            bgPath.rewind();
            AndroidUtilities.rectTmp.set(0, top, getWidth(), getHeight() + R);
            bgPath.addRoundRect(AndroidUtilities.rectTmp, R, R, Path.Direction.CW);
            canvas.drawPath(bgPath, bgPaint);

            super.dispatchDraw(canvas);
        }

        @Override
        public void setTranslationY(float translationY) {
            super.setTranslationY(translationY);
            topBulletinContainer.setTranslationY(-topBulletinContainer.getTop() - topBulletinContainer.getHeight() + translationY + Math.max(AndroidUtilities.statusBarHeight + dp(56) + topBulletinContainer.getHeight(), getSheetTop()));
        }

        private Boolean lightStatusBarFull;
        private void updateLightStatusBar(boolean full) {
            if (lightStatusBarFull == null || lightStatusBarFull != full) {
                lightStatusBarFull = full;
                AndroidUtilities.setLightStatusBar(getWindow(), AndroidUtilities.computePerceivedBrightness(
                    full ?
                        getThemedColor(Theme.key_dialogBackground) :
                        Theme.blendOver(
                            getThemedColor(Theme.key_actionBarDefault),
                            0x33000000
                        )
                ) > .721f);
            }
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(heightMeasureSpec), MeasureSpec.EXACTLY));
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            Bulletin.addDelegate(this, new Bulletin.Delegate() {
                @Override
                public int getBottomOffset(int tag) {
                    return AndroidUtilities.dp(16);
                }
            });
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            Bulletin.removeDelegate(this);
        }
    
        @Override
        public void updateColors() {
            try {
                bgPaint.setColor(getThemedColor(Theme.key_dialogBackground));
                invalidate();
        
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
}

    public static String capitalFirst(String text) {
        if (text == null || text.length() <= 0) {
            return null;
        }
        return text.substring(0, 1).toUpperCase() + text.substring(1);
    }

    public static CharSequence capitalFirst(CharSequence text) {
        if (text == null || text.length() <= 0) {
            return null;
        }
        SpannableStringBuilder builder = text instanceof SpannableStringBuilder ? (SpannableStringBuilder) text : SpannableStringBuilder.valueOf(text);
        String string = builder.toString();
        builder.replace(0, 1, string.substring(0, 1).toUpperCase());
        return builder;
    }

    public static String lowerFirst(String text) {
        if (text == null || text.length() <= 0) {
            return null;
        }
        return text.substring(0, 1).toLowerCase() + text.substring(1);
    }

    public static CharSequence lowerFirst(CharSequence text) {
        if (text == null || text.length() <= 0) {
            return null;
        }
        SpannableStringBuilder builder = text instanceof SpannableStringBuilder ? (SpannableStringBuilder) text : SpannableStringBuilder.valueOf(text);
        String string = builder.toString();
        builder.replace(0, 1, string.substring(0, 1).toLowerCase());
        return builder;
    }

    public static String languageName(String locale) {
        return languageName(locale, null, null);
    }

    public static String languageName(String locale, boolean[] accusative) {
        return languageName(locale, accusative, null);
    }

    public static String languageName(String locale, boolean[] accusative, boolean[] genitive) {
        return languageName(locale, accusative, genitive, false);
    }

    /**
     * languageName, with a name taken from the system spelled in the app's language. Locale.getDefault() isn't that:
     * Android puts it back to the device's language on a configuration change.
     */
    public static String appLanguageName(String locale) {
        return languageName(locale, null, null, true);
    }

    public static String appLanguageName(String locale, boolean[] accusative) {
        return languageName(locale, accusative, null, true);
    }

    public static String appLanguageName(String locale, boolean[] accusative, boolean[] genitive) {
        return languageName(locale, accusative, genitive, true);
    }

    public static String appLanguageNameCapital(String locale) {
        return capitalFirst(appLanguageName(locale));
    }

    private static String languageName(String locale, boolean[] accusative, boolean[] genitive, boolean inAppLanguage) {
        if (locale == null || locale.equals(TranslateController.UNKNOWN_LANGUAGE) || locale.equals("auto")) {
            return null;
        }

        String simplifiedLocale = locale.split("_")[0];
        if ("nb".equals(simplifiedLocale)) {
            simplifiedLocale = "no";
        }

        // getting localized language name in accusative case
        if (accusative != null) {
            String localed = LocaleController.getString("TranslateLanguage" + simplifiedLocale.toUpperCase());
            if (accusative[0] = (localed != null && !localed.startsWith("LOC_ERR"))) {
                return localed;
            }
        }
        // getting localized language name in genitive case
        if (genitive != null) {
            String localed = LocaleController.getString("TranslateLanguageGenitive" + simplifiedLocale.toUpperCase());
            if (genitive[0] = (localed != null && !localed.startsWith("LOC_ERR"))) {
                return localed;
            }
        }

        // getting language name from system
        Locale displayLocale = inAppLanguage ? LocaleController.getInstance().getCurrentLocale() : null;
        if (displayLocale == null) displayLocale = Locale.getDefault();
        String systemLangName = systemLanguageName(locale, false, displayLocale);
        if (systemLangName == null) {
            systemLangName = systemLanguageName(simplifiedLocale, false, displayLocale);
        }
        if (systemLangName != null) {
            return systemLangName;
        }

        // getting language name from lang packs
        if ("no".equals(locale)) {
            locale = "nb";
        }
        final LocaleController.LocaleInfo currentLanguageInfo = LocaleController.getInstance().getCurrentLocaleInfo();
        final LocaleController.LocaleInfo thisLanguageInfo = LocaleController.getInstance().getBuiltinLanguageByPlural(locale);
        if (thisLanguageInfo == null) {
            return null;
        }
        boolean isCurrentLanguageEnglish = currentLanguageInfo != null && "en".equals(currentLanguageInfo.pluralLangCode);
        if (isCurrentLanguageEnglish) {
            return thisLanguageInfo.nameEnglish;
        } else {
            return thisLanguageInfo.name;
        }
    }

    public static String languageNameCapital(String locale) {
        String lng = languageName(locale);
        if (lng == null) return null;
        return lng.substring(0, 1).toUpperCase() + lng.substring(1);
    }

    public static String systemLanguageName(String langCode) {
        return systemLanguageName(langCode, false);
    }

    private static HashMap<String, Locale> localesByCode;
    public static String systemLanguageName(String langCode, boolean inItsOwnLocale) {
        return systemLanguageName(langCode, inItsOwnLocale, Locale.getDefault());
    }

    private static String systemLanguageName(String langCode, boolean inItsOwnLocale, Locale displayLocale) {
        if (langCode == null) {
            return null;
        }
        if (localesByCode == null) {
            localesByCode = new HashMap<>();
            try {
                Locale[] allLocales = Locale.getAvailableLocales();
                for (int i = 0; i < allLocales.length; ++i) {
                    localesByCode.put(allLocales[i].getLanguage(), allLocales[i]);
                    String region = allLocales[i].getCountry();
                    if (region != null && region.length() > 0) {
                        localesByCode.put(allLocales[i].getLanguage() + "-" + region.toLowerCase(), allLocales[i]);
                    }
                }
            } catch (Exception ignore) {}
        }
        langCode = langCode.replace("_", "-").toLowerCase();
        try {
            Locale locale = localesByCode.get(langCode);
            if (locale != null) {
                String name = locale.getDisplayLanguage(inItsOwnLocale ? locale : displayLocale);
                if (langCode.contains("-")) {
                    String region = locale.getDisplayCountry(inItsOwnLocale ? locale : displayLocale);
                    if (!TextUtils.isEmpty(region)) {
                        name += " (" + region + ")";
                    }
                }
                return name;
            }
        } catch (Exception ignore) {}
        return null;
    }


    @Override
    public void show() {
        super.show();
        refreshProviderDropdown();
        if (!oriGramStarted) {
            oriGramStarted = true;
            translate();
        }
        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.emojiLoaded);
    }

    @Override
    public void dismiss() {
        cancelOriGramTranslation();
        super.dismiss();
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.emojiLoaded);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.emojiLoaded) {
            loadingTextView.invalidate();
            textView.invalidate();
        }
    }

    public static TranslateAlert2 showAlert(Context context, BaseFragment fragment, int currentAccount, TLRPC.InputPeer peer, int msgId, boolean sum, String fromLanguage, String toLanguage, CharSequence text, ArrayList<TLRPC.MessageEntity> entities, boolean noforwards, Utilities.CallbackReturn<URLSpan, Boolean> onLinkPress, Runnable onDismiss) {
        return showAlertWithProvider(context, fragment, currentAccount, peer, msgId, sum, fromLanguage, toLanguage, text, entities, noforwards, onLinkPress, onDismiss, 0);
    }

    public static TranslateAlert2 showAlertWithProvider(Context context, BaseFragment fragment, int currentAccount, TLRPC.InputPeer peer, int msgId, boolean sum, String fromLanguage, String toLanguage, CharSequence text, ArrayList<TLRPC.MessageEntity> entities, boolean noforwards, Utilities.CallbackReturn<URLSpan, Boolean> onLinkPress, Runnable onDismiss, int provider) {
        TranslateAlert2 alert = new TranslateAlert2(context, fromLanguage, toLanguage, text, entities, peer, msgId, sum, null, null) {
            @Override
            public void dismiss() {
                super.dismiss();
                if (onDismiss != null) {
                    onDismiss.run();
                }
            }
        };
        alert.oriGramProviderOverride = provider;
        alert.setNoforwards(noforwards);
        alert.setFragment(fragment);
        alert.setOnLinkPress(onLinkPress);
        if (fragment != null) {
            if (fragment.getParentActivity() != null) {
                fragment.showDialog(alert);
            }
        } else {
            alert.show();
        }
        return alert;
    }

    public static TranslateAlert2 showAlert(Context context, BaseFragment fragment, int currentAccount, TLRPC.InputPeer peer, int msgId, String fromLanguage, String toLanguage, TL_iv.RichMessage richMessage, boolean noforwards, Utilities.CallbackReturn<URLSpan, Boolean> onLinkPress, Runnable onDismiss) {
        if (context == null) {
            return null;
        }
        TranslateAlert2 alert = new TranslateAlert2(context, fromLanguage, toLanguage, null, null, peer, msgId, false, richMessage, null) {
            @Override
            public void dismiss() {
                super.dismiss();
                if (onDismiss != null) {
                    onDismiss.run();
                }
            }
        };
        alert.setNoforwards(noforwards);
        alert.setFragment(fragment);
        alert.setOnLinkPress(onLinkPress);
        if (fragment != null) {
            if (fragment.getParentActivity() != null) {
                fragment.showDialog(alert);
            }
        } else {
            alert.show();
        }
        return alert;
    }

    public static TranslateAlert2 showAlert(Context context, BaseFragment fragment, int currentAccount, String fromLanguage, String toLanguage, CharSequence text, ArrayList<TLRPC.MessageEntity> entities, boolean noforwards, Utilities.CallbackReturn<URLSpan, Boolean> onLinkPress, Runnable onDismiss) {
        if (context == null) {
            return null;
        }
        TranslateAlert2 alert = new TranslateAlert2(context, fromLanguage, toLanguage, text, entities, null) {
            @Override
            public void dismiss() {
                super.dismiss();
                if (onDismiss != null) {
                    onDismiss.run();
                }
            }
        };
        alert.setNoforwards(noforwards);
        alert.setFragment(fragment);
        alert.setOnLinkPress(onLinkPress);
        if (fragment != null) {
            if (fragment.getParentActivity() != null) {
                fragment.showDialog(alert);
            }
        } else {
            alert.show();
        }
        return alert;
    }

    public static String getToLanguage() {
        return MessagesController.getGlobalMainSettings().getString("translate_to_language", LocaleController.getInstance().getCurrentLocale().getLanguage());
    }

    public static void setToLanguage(String toLang) {
        MessagesController.getGlobalMainSettings().edit().putString("translate_to_language", toLang).apply();
    }

    public static void resetToLanguage() {
        MessagesController.getGlobalMainSettings().edit().remove("translate_to_language").apply();
    }

    @Override
    public void onThemeColorsChanged() {
        super.onThemeColorsChanged();
        refreshProviderDropdown();
        try {
            final int handleColor = getThemedColor(Theme.key_chat_TextSelectionCursor);
            if (handleColor != lastHandleColor) {
                lastHandleColor = handleColor;
                if (textSelectHandleLeft != null) {
                    textSelectHandleLeft.setColorFilter(handleColor, PorterDuff.Mode.SRC_IN);
                }
                if (textSelectHandleRight != null) {
                    textSelectHandleRight.setColorFilter(handleColor, PorterDuff.Mode.SRC_IN);
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }
}
