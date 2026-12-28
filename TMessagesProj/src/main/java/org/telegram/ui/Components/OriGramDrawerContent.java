package org.telegram.ui.Components;

import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** The real navigation action area and the settings sample share the same rows. */
public final class OriGramDrawerContent {
    private OriGramDrawerContent() {}
    private static int dp(float v) { return AndroidUtilities.dp(v); }

    public static void populate(LinearLayout host, Theme.ResourcesProvider provider, boolean dark,
                                Predicate<OriGramDrawerItems.Item> available,
                                Consumer<OriGramDrawerItems.Item> action) {
        host.removeAllViews();
        for (ArrayList<OriGramDrawerItems.Item> group : OriGramDrawerItems.rows()) {
            ArrayList<OriGramDrawerItems.Item> shown = new ArrayList<>();
            for (OriGramDrawerItems.Item item : group) {
                if (OriGramDrawerItems.isVisible(item) && available.test(item)) shown.add(item);
            }
            if (shown.isEmpty()) continue;
            boolean compact = shown.size() > 1;
            LinearLayout row = new LinearLayout(host.getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            for (OriGramDrawerItems.Item item : shown) {
                CharSequence label = LocaleController.getString(item.label(dark));
                View cell = createCell(host.getContext(), provider, item.icon(dark), label, compact,
                        action == null ? null : () -> action.accept(item));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                if (row.getChildCount() != 0) lp.leftMargin = dp(4);
                row.addView(cell, lp);
            }
            host.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    public static View createCell(Context context, Theme.ResourcesProvider provider, int icon,
                             CharSequence label, boolean compact, Runnable action) {
        int ink = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, provider);
        LinearLayout cell = new LinearLayout(context);
        cell.setOrientation(LinearLayout.HORIZONTAL);
        cell.setGravity(compact ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
        cell.setPadding(dp(compact ? 6 : 14), dp(10), dp(compact ? 6 : 14), dp(10));
        cell.setMinimumHeight(dp(50));
        cell.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(18), 0,
                Theme.getColor(Theme.key_listSelector, provider), 0xFF000000));
        ImageView image = new ImageView(context);
        image.setImageResource(icon);
        image.setImageTintList(ColorStateList.valueOf(ink));
        image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        cell.addView(image, new LinearLayout.LayoutParams(dp(24), dp(24)));
        if (!compact) {
            TextView title = new TextView(context);
            title.setText(label);
            title.setTextSize(16);
            title.setTextColor(ink);
            title.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.leftMargin = dp(16);
            cell.addView(title, lp);
        }
        cell.setContentDescription(label);
        if (action != null) {
            cell.setFocusable(true);
            cell.setOnClickListener(v -> action.run());
            if (compact && Build.VERSION.SDK_INT >= 26) cell.setTooltipText(label);
        }
        return cell;
    }
}
