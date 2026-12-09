package org.telegram.ui.Components;

import android.view.View;
import android.view.Gravity;
import android.widget.FrameLayout;
import org.telegram.messenger.AndroidUtilities;

import org.telegram.messenger.IMapsProvider;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.OriGramMapsProvider;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.ActionBarMenuSubItem;
import org.telegram.ui.ActionBar.Theme;

public final class OriGramMapStyleMenu {
    private static final String[] NAMES = {"", "Liberty", "Bright", "Positron", "Dark", "Fiord"};

    private OriGramMapStyleMenu() {}

    private static String localized(ActionBarMenuItem button, int id) {
        android.content.res.Configuration config = new android.content.res.Configuration(button.getContext().getResources().getConfiguration());
        config.setLocale(java.util.Locale.forLanguageTag(OriGramSettingsStrings.language()));
        return button.getContext().createConfigurationContext(config).getString(id);
    }

    public static void populate(ActionBarMenuItem button, Theme.ResourcesProvider resourcesProvider) {
        for (int i = 0; i < NAMES.length; i++) {
            int id = OriGramMapsProvider.STYLE_AUTO + i;
            CharSequence label = i == 0 ? localized(button, R.string.OriGramMapStyleAuto) : NAMES[i];
            ActionBarMenuSubItem item = button.addSubItem(id, 0, null, label, true, false, resourcesProvider);
            item.setPadding(AndroidUtilities.dp(6), 0, AndroidUtilities.dp(6), 0);
            item.textView.setGravity(Gravity.CENTER);
            item.textView.setPadding(AndroidUtilities.dp(8), 0, AndroidUtilities.dp(8), 0);
            item.textView.setTypeface(AndroidUtilities.bold());
            item.textView.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, AndroidUtilities.dp(40), Gravity.CENTER));
        }
        button.setContentDescription(localized(button, R.string.OriGramMapStyle));
        refresh(button);
    }

    public static void refresh(ActionBarMenuItem button) {
        if (button == null) return;
        int selected = OriGramMapsProvider.getSelectedStyle();
        for (int i = 0; i < NAMES.length; i++) {
            int id = OriGramMapsProvider.STYLE_AUTO + i;
            View item = button.getSubItem(id);
            if (item instanceof ActionBarMenuSubItem) {
                ActionBarMenuSubItem row = (ActionBarMenuSubItem) item;
                boolean active = id == selected;
                row.setSelected(active);
                row.setTextColor(Theme.getColor(active ? Theme.key_featuredStickers_buttonText
                        : Theme.key_actionBarDefaultSubmenuItem));
                row.textView.setBackground(active ? Theme.createRoundRectDrawable(
                        AndroidUtilities.dp(16), Theme.getColor(Theme.key_featuredStickers_addButton)) : null);
            }
        }
    }

    public static boolean handle(int id, IMapsProvider.IMap map, ActionBarMenuItem button) {
        if (!OriGramMapsProvider.isStyleId(id)) return false;
        OriGramMapsProvider.selectStyle(id);
        if (map != null) map.setMapType(id);
        refresh(button);
        return true;
    }
}
