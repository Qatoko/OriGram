package org.telegram.ui;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.OriGramChatListEditor;
import org.telegram.ui.Components.OriGramPreviewLayout;

/** Folder bar settings are separate from the native account filter list. */
public final class OriGramFolderAppearanceActivity extends BaseFragment {
    private OriGramChatListEditor editor;

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitle("ru".equals(OriGramSettingsStrings.language()) ? "Панель папок" : "Folder bar");
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) {
                if (id == -1 && OriGramFolderAppearanceActivity.this.onBackPressed(true)) finishFragment();
            }
        });
        FrameLayout root = new FrameLayout(context);
        fragmentView = root;
        editor = new OriGramChatListEditor(context, currentAccount, resourceProvider, () -> {
            if (onBackPressed(true)) finishFragment();
        }, true);
        root.addView(editor, LayoutHelper.createFrame(-1, -1));
        editor.updateInsets(0, OriGramPreviewLayout.bottomInset(root, null, mSystemInsets.bottom));
        return root;
    }

    @Override public void onInsets(int left, int top, int right, int bottom) {
        super.onInsets(left, top, right, bottom);
        if (editor != null) editor.updateInsets(0, bottom);
    }

    @Override public boolean onBackPressed(boolean invoked) {
        if (editor != null && editor.handleBackOverlay(invoked)) return false;
        return super.onBackPressed(invoked);
    }
}
