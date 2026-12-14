package org.telegram.ui.Components;

import android.content.Context;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.Theme;

/** One shared timestamp toggle for the chat and chat-list appearance editors. */
public final class OriGramSecondsControl extends OriGramToggleButton {
    public OriGramSecondsControl(Context context, Theme.ResourcesProvider provider, int area, Runnable changed) {
        super(context, provider, LocaleController.getString(R.string.OriGramShowSeconds));
        setMutedAccent(true);
        setLabelIcon(R.drawable.origram_weather_lucide_timer);
        setOnClickListener(v -> {
            SharedConfig.setOriGramSeconds(area, !SharedConfig.getOriGramSeconds(area));
            refresh();
            if (changed != null) changed.run();
        });
        refresh();
    }

    public void refresh() {
        setChecked(SharedConfig.oriGramChatSeconds);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        refresh();
    }
}
