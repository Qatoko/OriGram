package org.telegram.ui.Components;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;

import java.util.function.IntPredicate;

/** A single tap translates only this message; a long press changes the saved default. */
public final class OriGramTranslationProviderSheet {
    private OriGramTranslationProviderSheet() {}

    private static final int[] PROVIDERS = {SharedConfig.TRANSLATE_TELEGRAM, SharedConfig.TRANSLATE_GOOGLE,
            SharedConfig.TRANSLATE_YANDEX, SharedConfig.TRANSLATE_MICROSOFT, SharedConfig.TRANSLATE_DEEPL};

    private static String tr(String ru, String en) {
        return "ru".equals(OriGramSettingsStrings.language()) ? ru : en;
    }

    public static void setDefaultProvider(int provider) {
        setDefaultProvider(provider, false);
    }

    /** Caller must have obtained consent to keep automatic chat translation when changing to an external provider. */
    public static void setDefaultProvider(int provider, boolean keepChatConsent) {
        boolean valid = false;
        for (int id : PROVIDERS) if (id == provider) valid = true;
        if (!valid || SharedConfig.translationProvider() == provider) return;
        // A provider switch must never silently enable sending the whole chat to a new service.
        SharedConfig.setTranslationExternalChat(false);
        SharedConfig.setTranslationOption(true, provider);
        if (keepChatConsent && OriGramTranslationEngine.external(provider)) SharedConfig.setTranslationExternalChat(true);
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            if (UserConfig.getInstance(account).isClientActivated()) {
                MessagesController.getInstance(account).getTranslateController().oriGramTranslationSettingsChanged();
            }
        }
    }

    private static void confirmDefaultProvider(BaseFragment fragment, int nextDefault) {
        Theme.ResourcesProvider resources = fragment.getResourceProvider();
                AndroidUtilities.runOnUIThread(() -> {
                    if (fragment.isFinished || fragment.getParentActivity() == null) return;
                    org.telegram.messenger.TranslateController controller = MessagesController.getInstance(fragment.getCurrentAccount()).getTranslateController();
                    boolean keepChat = controller.isChatTranslateEnabled();
                    Runnable apply = () -> {
                        controller.setChatTranslateEnabled(keepChat);
                        setDefaultProvider(nextDefault, keepChat);
                    };
                    if (!OriGramTranslationEngine.external(nextDefault)) {
                        apply.run();
                        return;
                    }
                    AlertDialog.Builder confirm = new AlertDialog.Builder(fragment.getParentActivity(), resources);
                    confirm.setTitle(OriGramTranslationEngine.name(nextDefault));
                    confirm.setMessage(keepChat
                            ? tr("Выбранный сервис также будет переводить чаты. Обычные сообщения передаются ему при переводе. Защищённые сообщения не отправляются.", "The selected service will also translate chats. Ordinary messages are sent to it when translated. Protected messages are not sent.")
                            : tr("При переводе выбранный текст передаётся этому сервису.", "When translating, selected text is sent to this service."));
                    confirm.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
                    confirm.setPositiveButton(LocaleController.getString(R.string.OK), (d, w) -> apply.run());
                    fragment.showDialog(confirm.create());
                }, 1);
    }

    /** The message menu owns this page and its native animated foreground transition. */
    public static void showInMenu(BaseFragment fragment,
            org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout popup,
            IntPredicate available, Utilities.Callback<Integer> once, Runnable close) {
        Context context = fragment.getParentActivity();
        if (context == null || fragment.isFinished || popup.getSwipeBack() == null) return;
        Theme.ResourcesProvider resources = fragment.getResourceProvider();
        LinearLayout page = new LinearLayout(context);
        page.setOrientation(LinearLayout.VERTICAL);
        TextView back = menuRow(context, resources, LocaleController.getString(R.string.Back));
        back.setOnClickListener(v -> popup.getSwipeBack().closeForeground());
        page.addView(back, new LinearLayout.LayoutParams(-1, -2));
        for (int provider : PROVIDERS) {
            boolean supported = available.test(provider);
            org.telegram.ui.ActionBar.ActionBarMenuSubItem row = new org.telegram.ui.ActionBar.ActionBarMenuSubItem(context, false, false, resources);
            row.setText(OriGramTranslationEngine.name(provider));
            row.setMinimumWidth(AndroidUtilities.dp(190));
            if (provider == SharedConfig.translationProvider()) {
                row.setTextColor(OriGramSettingsCapsules.selectionLabelColor(resources, true));
                row.setSelected(true);
            }
            row.setAlpha(supported ? 1f : .45f);
            row.setOnClickListener(v -> {
                if (!available.test(provider)) {
                    Toast.makeText(context, tr("Переводчик недоступен для этого сообщения или языка.",
                            "Translator unavailable for this message or language."), Toast.LENGTH_SHORT).show();
                    return;
                }
                close.run();
                AndroidUtilities.runOnUIThread(() -> {
                    if (!fragment.isFinished && fragment.getParentActivity() != null) once.run(provider);
                });
            });
            Runnable setDefault = () -> {
                if (provider != SharedConfig.translationProvider()) {
                    close.run();
                    confirmDefaultProvider(fragment, provider);
                }
            };
            row.setOriGramSecondaryAction(tr("Использовать по умолчанию", "Use as default"), setDefault);
            row.setOnLongClickListener(v -> { setDefault.run(); return true; });
            page.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        // A dynamically added page has no measured size until the next layout.
        // Start the transition only after the actual page bounds are available.
        final int index = popup.addViewToSwipeBack(page);
        page.addOnLayoutChangeListener(new android.view.View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(android.view.View v, int left, int top, int right, int bottom,
                    int oldLeft, int oldTop, int oldRight, int oldBottom) {
                if (right <= left || bottom <= top) return;
                v.removeOnLayoutChangeListener(this);
                popup.post(() -> {
                    if (popup.isAttachedToWindow() && page.getParent() == popup.getSwipeBack()) {
                        popup.getSwipeBack().openForeground(index);
                    }
                });
            }
        });
        page.requestLayout();
    }

    private static TextView menuRow(Context context, Theme.ResourcesProvider resources, CharSequence label) {
        TextView row = TranslateAlert2.translationChoice(context, resources, label, false);
        row.setMinWidth(AndroidUtilities.dp(190));
        return row;
    }

    public static void show(BaseFragment fragment, IntPredicate available, Utilities.Callback<Integer> once) {
        Context context = fragment.getParentActivity();
        if (context == null || fragment.isFinished) return;
        Theme.ResourcesProvider resources = fragment.getResourceProvider();
        BottomSheet sheet = new BottomSheet(context, false, resources);
        sheet.setOriGramDragHandle(true);
        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));

        TextView title = new TextView(context);
        title.setText(tr("Переводчик", "Translator"));
        title.setTextSize(20);
        title.setTypeface(AndroidUtilities.bold());
        title.setGravity(Gravity.CENTER);
        title.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resources));
        title.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(8), AndroidUtilities.dp(16), AndroidUtilities.dp(4));
        content.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView hint = new TextView(context);
        hint.setText(tr("Нажатие — перевод один раз. Удержание — по умолчанию. Текст передаётся выбранному сервису.",
                "Tap to translate once. Hold to set as default. Text is sent to the selected service."));
        hint.setTextSize(13);
        hint.setGravity(Gravity.CENTER);
        hint.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText6, resources));
        hint.setPadding(AndroidUtilities.dp(20), 0, AndroidUtilities.dp(20), AndroidUtilities.dp(8));
        content.addView(hint, new LinearLayout.LayoutParams(-1, -2));

        int[] pending = {0};
        int[] defaultPending = {-1};
        for (int i = 0; i < PROVIDERS.length; i++) {
            final int provider = PROVIDERS[i];
            TextView row = TranslateAlert2.translationChoice(context, resources,
                    OriGramTranslationEngine.name(provider), provider == SharedConfig.translationProvider());
            row.setAlpha(available.test(provider) ? 1f : .45f);
            row.setOnClickListener(v -> {
                if (pending[0] != 0 || defaultPending[0] >= 0) return;
                if (!available.test(provider)) {
                    Toast.makeText(context, tr("Переводчик недоступен для этого сообщения или языка.",
                            "Translator unavailable for this message or language."), Toast.LENGTH_SHORT).show();
                    return;
                }
                pending[0] = provider;
                sheet.dismiss();
            });
            row.setOnLongClickListener(v -> {
                if (pending[0] != 0 || defaultPending[0] >= 0) return true;
                if (provider == SharedConfig.translationProvider()) return true;
                defaultPending[0] = provider;
                sheet.dismiss();
                return true;
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.leftMargin = lp.rightMargin = AndroidUtilities.dp(12);
            lp.bottomMargin = AndroidUtilities.dp(4);
            content.addView(row, lp);
        }
        sheet.setOriGramNavigationScroll(scroll);
        sheet.setCustomView(scroll);
        fragment.showDialog(sheet, dialog -> {
            int nextDefault = defaultPending[0];
            if (nextDefault >= 0) {
                confirmDefaultProvider(fragment, nextDefault);
                return;
            }
            int provider = pending[0];
            if (provider != 0) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (!fragment.isFinished && fragment.getParentActivity() != null) once.run(provider);
                }, 1);
            }
        });
    }
}
