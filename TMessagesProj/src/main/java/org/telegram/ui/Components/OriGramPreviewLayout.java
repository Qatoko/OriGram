package org.telegram.ui.Components;

import android.content.Context;
import android.widget.LinearLayout;
import android.view.View;
import android.view.ViewGroup;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.ActionBar;

/** Shared geometry for fullscreen preview editors, independent of their rendering host. */
public final class OriGramPreviewLayout {
    private OriGramPreviewLayout() {}

    /** Common in-fragment vertical container for a preview and its settings panel. */
    public static class Host extends LinearLayout {
        public Host(Context context) {
            super(context);
            setOrientation(VERTICAL);
        }
    }

    public static final int PREVIEW_SIDE_DP = 12;
    public static final int PREVIEW_TOP_DP = 6;
    public static final int PREVIEW_BOTTOM_DP = 8;
    public static final int CONTENT_BOTTOM_DP = 8;
    public static final int HANDLE_DP = 12;
    public static final int HEADER_DP = 48;
    public static final int TAB_BOTTOM_DP = 6;

    private static int dp(float value) { return AndroidUtilities.dp(value); }

    /** Settings lists may extend past the root for the glass capture. Their
     * overscan is not an additional system inset. */
    public static int topInset(View list, boolean removeHeader) {
        if (list == null) return 0;
        int top = list.getPaddingTop();
        if (list.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            top += ((ViewGroup.MarginLayoutParams) list.getLayoutParams()).topMargin;
        }
        if (removeHeader) top -= ActionBar.getCurrentActionBarHeight();
        return Math.max(0, top);
    }

    /** The caller supplies its existing host inset as fallback for early layout. */
    public static int bottomInset(View view, View fallbackView, int fallback) {
        int bottom = Math.max(0, fallback);
        WindowInsetsCompat insets = view == null ? null : ViewCompat.getRootWindowInsets(view);
        if (insets == null && fallbackView != null) insets = ViewCompat.getRootWindowInsets(fallbackView);
        if (insets != null) {
            bottom = Math.max(bottom, insets.getInsetsIgnoringVisibility(
                    WindowInsetsCompat.Type.navigationBars() | WindowInsetsCompat.Type.displayCutout()).bottom);
            bottom = Math.max(bottom, insets.getInsets(WindowInsetsCompat.Type.mandatorySystemGestures()).bottom);
        }
        return bottom;
    }

    public static int contentBottom(int navigationInset) {
        return Math.max(0, navigationInset) + dp(CONTENT_BOTTOM_DP);
    }

    public static void setBottomPadding(View scroll, int padding) {
        if (scroll != null && scroll.getPaddingBottom() != padding) {
            scroll.setPadding(scroll.getPaddingLeft(), scroll.getPaddingTop(), scroll.getPaddingRight(), padding);
        }
    }

    public static int availableHeight(int heightSpec, View host) {
        return Math.max(0, View.MeasureSpec.getSize(heightSpec) - host.getPaddingTop() - host.getPaddingBottom());
    }

    public static int panelChrome(int panelPadding) {
        return dp(HANDLE_DP + HEADER_DP + OriGramPreviewEditor.TAB_HEIGHT + TAB_BOTTOM_DP)
                + Math.max(0, panelPadding);
    }

    public static int previewGap() {
        return dp(PREVIEW_TOP_DP) + dp(PREVIEW_BOTTOM_DP);
    }

    /** Reserve controls first on short windows, then fit the actual preview.
     * The preview may scroll rather than pushing controls under system bars. */
    public static int fitPreview(int available, int desired, int chrome, int minimumBody) {
        return Math.max(0, Math.min(Math.max(0, desired),
                available - Math.max(0, chrome) - Math.max(0, minimumBody) - previewGap()));
    }

    public static int panelHeight(int available, int previewHeight) {
        return Math.max(0, available - Math.max(0, previewHeight) - previewGap());
    }

    public static int bodyHeight(int available, int previewHeight, int chrome) {
        return Math.max(0, panelHeight(available, previewHeight) - Math.max(0, chrome));
    }

    /** The weather preview is live and has its own preferred aspect ratio.
     * Apply the same control reservation without forcing a fixed preview size. */
    public static int weatherPreviewCap(int available, int fullHeight) {
        return fitPreview(available, Math.round(fullHeight * .42f), dp(210) - previewGap(), 0);
    }
}
