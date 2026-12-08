package org.telegram.ui;

import static org.telegram.messenger.OriGramSettingsStrings.ogText;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/** Device-wide, opt-in performance settings. Account data caches are unaffected. */
public class OriGramPerformanceActivity extends UniversalFragment {
    private static final String PREFS = "origram_performance";
    private static final String PROFILE = "preload_profile";
    private static final String ARTICLES = "preload_articles";
    private static final int ID_PROFILE = 1;
    private static final int ID_ARTICLES = 2;

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean preloadProfile() { return prefs().getBoolean(PROFILE, false); }
    public static boolean preloadArticles() { return prefs().getBoolean(ARTICLES, false); }

    @Override protected boolean useSimpleActionBar() { return true; }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        return fragmentView;
    }

    @Override protected RecyclerListView getListViewForSimpleGlass() { return listView; }
    @Override public boolean isSupportEdgeToEdge() { return true; }
    @Override protected CharSequence getTitle() { return ogText("performance"); }

    @Override protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(ogText("preloading")));
        items.add(UItem.asCheck(ID_PROFILE, ogText("preload_profile")).setChecked(preloadProfile()));
        items.add(UItem.asCheck(ID_ARTICLES, ogText("preload_articles")).setChecked(preloadArticles()));
        items.add(UItem.asShadow(ogText("preloading_info")));
    }

    @Override protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_PROFILE) {
            prefs().edit().putBoolean(PROFILE, !preloadProfile()).apply();
        } else if (item.id == ID_ARTICLES) {
            prefs().edit().putBoolean(ARTICLES, !preloadArticles()).apply();
        } else {
            return;
        }
        listView.adapter.update(true);
    }

    @Override protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
