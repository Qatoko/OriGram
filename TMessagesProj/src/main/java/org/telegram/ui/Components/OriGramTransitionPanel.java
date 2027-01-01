package org.telegram.ui.Components;

import static org.telegram.messenger.OriGramSettingsStrings.ogText;

/** Labels for the available screen transition styles. */
public final class OriGramTransitionPanel {
    private OriGramTransitionPanel() {}

    public static String[] styleLabels() {
        return new String[]{ogText("predictive_back_horizontal"), ogText("predictive_back_classic"),
                ogText("predictive_back_depth"), ogText("predictive_back_vertical"),
                ogText("predictive_back_book"), ogText("predictive_back_liquid"),
                ogText("predictive_back_cube"), ogText("predictive_back_space")};
    }
}
