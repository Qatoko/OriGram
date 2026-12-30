package org.telegram.ui.Components;

import android.content.Context;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.Theme;

/** One shared timestamp toggle for the chat and chat-list appearance editors. */
public final class OriGramSecondsControl extends OriGramToggleButton {
    private final int area;
    public OriGramSecondsControl(Context context, Theme.ResourcesProvider provider, int area, Runnable changed) {
        this(context, provider, area, null, changed);
    }

    public OriGramSecondsControl(Context context, Theme.ResourcesProvider provider, int area,
                                Runnable beforeChange, Runnable changed) {
        super(context, provider, LocaleController.getString(R.string.OriGramShowSeconds));
        this.area = area;
        setLabelIcon(R.drawable.msg_stories_timer);
        setOnClickListener(v -> {
            if (beforeChange != null) beforeChange.run();
            SharedConfig.setOriGramSeconds(area, !SharedConfig.getOriGramSeconds(area));
            refresh();
            if (changed != null) changed.run();
        });
        refresh();
    }

    public void refresh() {
        setChecked(SharedConfig.getOriGramSeconds(area));
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        refresh();
    }
}
