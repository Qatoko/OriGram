package org.telegram.ui.minigames;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.OriGramSettingsStrings;

/** Private, local game host. No messaging, account, or network dependencies. */
public final class OriGramGameActivity extends Activity {
    private OriGramGameView gameView;
    private Button pauseButton;
    private boolean resumed;
    private boolean manuallyPaused;

    public static void open(Activity activity) {
        activity.startActivity(new Intent(activity, OriGramGameActivity.class));
    }

    private static String text(String key) {
        return OriGramSettingsStrings.ogText(key);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        manuallyPaused = state != null && state.getBoolean("paused");
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xff14191e);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        root.addView(layout, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);
        Button exit = new Button(this);
        exit.setText(text("minigames_exit"));
        exit.setOnClickListener(v -> finish());
        header.addView(exit);
        TextView title = new TextView(this);
        title.setText(text("cvs_title"));
        title.setGravity(Gravity.CENTER);
        title.setTextColor(0xfff0f3f5);
        title.setTextSize(18);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        pauseButton = new Button(this);
        pauseButton.setOnClickListener(v -> {
            manuallyPaused = !manuallyPaused;
            refreshRunning();
        });
        header.addView(pauseButton);
        layout.addView(header, new LinearLayout.LayoutParams(-1, -2));
        gameView = new OriGramGameView(this, new OriGramGameView.TestScene());
        gameView.setContentDescription(text("cvs_test_hint"));
        layout.addView(gameView, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView hint = new TextView(this);
        hint.setText(text("cvs_test_hint"));
        hint.setGravity(Gravity.CENTER);
        hint.setTextColor(0xffaeb9c4);
        hint.setTextSize(13);
        hint.setPadding(0, 0, 0, 8);
        layout.addView(hint, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        root.requestApplyInsets();
        refreshRunning();
    }

    private void refreshRunning() {
        if (gameView == null) return;
        gameView.setRunning(resumed && hasWindowFocus() && !manuallyPaused);
        pauseButton.setText(text(manuallyPaused ? "minigames_resume" : "minigames_pause"));
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        refreshRunning();
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        refreshRunning();
    }

    @Override protected void onPause() {
        resumed = false;
        refreshRunning();
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        outState.putBoolean("paused", manuallyPaused);
        super.onSaveInstanceState(outState);
    }

    @Override protected void onDestroy() {
        if (gameView != null) gameView.setRunning(false);
        super.onDestroy();
    }
}
