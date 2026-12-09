package org.telegram.ui.Components;

import android.view.View;

import org.telegram.messenger.IMapsProvider;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.OriGramMapsProvider;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.ActionBarMenuSubItem;
import org.telegram.ui.ActionBar.Theme;

public final class OriGramMapStyleMenu {
    private static final String[] NAMES = {"", "Liberty", "Bright", "Positron", "Dark", "Fiord"};

    private OriGramMapStyleMenu() {}

    public static void populate(ActionBarMenuItem button, Theme.ResourcesProvider resourcesProvider) {
        for (int i = 0; i < NAMES.length; i++) {
            int id = OriGramMapsProvider.STYLE_AUTO + i;
            CharSequence label = i == 0 ? LocaleController.getString(R.string.OriGramMapStyleAuto) : NAMES[i];
            button.addSubItem(id, R.drawable.msg_map, null, label, true, true, resourcesProvider);
        }
        button.setContentDescription(LocaleController.getString(R.string.OriGramMapStyle));
        refresh(button);
    }

    public static void refresh(ActionBarMenuItem button) {
        if (button == null) return;
        int selected = OriGramMapsProvider.getSelectedStyle();
        for (int i = 0; i < NAMES.length; i++) {
            int id = OriGramMapsProvider.STYLE_AUTO + i;
            View item = button.getSubItem(id);
            if (item instanceof ActionBarMenuSubItem) {
                ((ActionBarMenuSubItem) item).setChecked(id == selected);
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
