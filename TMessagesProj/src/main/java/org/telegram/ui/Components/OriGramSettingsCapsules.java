package org.telegram.ui.Components;

import android.graphics.Paint;
import android.graphics.Path;
import androidx.core.graphics.ColorUtils;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;
import java.util.function.IntPredicate;

/** Shared grouped settings surface. Headers belong to the same section as its controls. */
public final class OriGramSettingsCapsules {
    private OriGramSettingsCapsules() {}

    public static void install(RecyclerListView list, Theme.ResourcesProvider provider, IntPredicate included) {
        list.setSections(view -> !java.util.Objects.equals(view.getTag(), RecyclerListView.TAG_NOT_SECTION),
                type -> included.test(type), AndroidUtilities.dp(12), AndroidUtilities.dp(20), true);
        list.setSectionsDrawBackground(true);
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        final float[] radii = new float[8];
        list.setSectionsBackgroundDrawer((canvas, rect, top, bottom, alpha) -> {
            int background = Theme.getColor(Theme.key_windowBackgroundGray, provider);
            int card = Theme.getColor(Theme.key_windowBackgroundWhite, provider);
            if (card == Theme.getColor(Theme.key_dialogBackground, provider)) {
                card = background;
                background = Theme.getColor(Theme.key_dialogBackground, provider);
            }
            paint.setColor(Theme.multAlpha(ColorUtils.blendARGB(background, card, .55f), alpha));
            if (top.equals(bottom)) {
                canvas.drawRoundRect(rect, top, top, paint);
            } else {
                radii[0] = radii[1] = radii[2] = radii[3] = top;
                radii[4] = radii[5] = radii[6] = radii[7] = bottom;
                path.rewind();
                path.addRoundRect(rect, radii, Path.Direction.CW);
                canvas.drawPath(path, paint);
            }
        });
    }
}
