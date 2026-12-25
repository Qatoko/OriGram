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

        BottomSheet.BottomSheetCell[] rows = new BottomSheet.BottomSheetCell[PROVIDERS.length];
        int[] pending = {0};
        for (int i = 0; i < PROVIDERS.length; i++) {
            final int provider = PROVIDERS[i];
            BottomSheet.BottomSheetCell row = rows[i] = new BottomSheet.BottomSheetCell(context, 0, resources);
            row.setTextAndIcon(OriGramTranslationEngine.name(provider), 0);
            row.setChecked(provider == SharedConfig.translationProvider());
            row.setAlpha(available.test(provider) ? 1f : .45f);
            row.setOnClickListener(v -> {
                if (pending[0] != 0) return;
                if (!available.test(provider)) {
                    Toast.makeText(context, tr("Переводчик недоступен для этого сообщения или языка.",
                            "Translator unavailable for this message or language."), Toast.LENGTH_SHORT).show();
                    return;
                }
                pending[0] = provider;
                sheet.dismiss();
            });
            row.setOnLongClickListener(v -> {
                if (pending[0] != 0) return true;
                setDefaultProvider(provider);
                for (int j = 0; j < rows.length; j++) {
                    if (rows[j] != null) rows[j].setChecked(PROVIDERS[j] == SharedConfig.translationProvider());
                }
                return true;
            });
            content.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        sheet.setCustomView(scroll);
        fragment.showDialog(sheet, dialog -> {
            int provider = pending[0];
            if (provider != 0) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (!fragment.isFinished && fragment.getParentActivity() != null) once.run(provider);
                }, 1);
            }
        });
    }
}
