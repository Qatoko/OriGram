package org.telegram.ui.Components;

import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;

/** The real composer and its isolated sample use the same shortcut labels and icons. */
final class OriGramComposerQuickMediaMenu {
    private OriGramComposerQuickMediaMenu() {}

    static void add(ItemOptions options, boolean photo, Runnable openPhoto,
                    boolean stickers, Runnable openStickers) {
        if (photo) options.add(R.drawable.msg_gallery,
                OriGramSettingsStrings.ogText("composer_recent_photo"), openPhoto);
        if (stickers) options.add(R.drawable.msg_sticker,
                OriGramSettingsStrings.ogText("composer_recent_stickers"), openStickers);
    }
}
