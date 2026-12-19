package org.telegram.ui.minigames;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.view.WindowManager;
import java.util.ArrayList;
import java.util.Random;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.SharedConfig;

/** Private local game host. Real roster is ephemeral and disabled with app passcode. */
public final class OriGramGameActivity extends Activity {
    private OriGramGameView gameView;
    private Button pauseButton;
    private boolean resumed;
    private boolean manuallyPaused;

    private int account;
    private boolean realRoster;
    private FrameLayout root;

    public static void open(Activity activity, int account) {
        if (!CvsRoster.accountValid(account)) return;
        Intent intent = new Intent(activity, OriGramGameActivity.class);
        intent.putExtra("account", account);
        activity.startActivity(intent);
    }

    private static String text(String key) {
        return OriGramSettingsStrings.ogText(key);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        account = getIntent().getIntExtra("account", -1);
        if (account < 0 || !CvsRoster.accountValid(account)) {
            finish();
            return;
        }
        // Never restore peer identities or a roster from Bundle/Intent.
        manuallyPaused = false;
        root = new FrameLayout(this);
        root.setBackgroundColor(0xff14191e);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        ArrayList<CvsRoster.Fighter> roster = CvsRoster.create(this, account, new Random());
        for (CvsRoster.Fighter fighter : roster) realRoster |= fighter.real;
        if (realRoster || !android.text.TextUtils.isEmpty(SharedConfig.passcodeHash)) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
        root.addView(new CvsRosterPicker(this, roster, this::finish, this::startBattle),
                new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        root.requestApplyInsets();
    }

    private void startBattle(CvsRoster.Fighter[] team) {
        if (!CvsRoster.accountValid(account) || (realRoster && !CvsRoster.realAllowed(account))) {
            finish();
            return;
        }
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        root.removeAllViews();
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
        CvsBoardScene scene = new CvsBoardScene(team);
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        Button[] choices = new Button[team.length];
        for (int i = 0; i < team.length; i++) {
            final int index = i;
            Button choice = new Button(this);
            choice.setSingleLine(true);
            choice.setEllipsize(android.text.TextUtils.TruncateAt.END);
            choice.setAllCaps(false);
            choice.setText(team[i].name + " · ★" + team[i].role.price);
            choices[i] = choice;
            choice.setOnClickListener(v -> {
                scene.setActiveFighter(index);
                for (int j = 0; j < choices.length; j++)
                    choices[j].setAlpha(j == index ? 1f : .65f);
            });
            choice.setAlpha(i == 0 ? 1f : .65f);
            toolbar.addView(choice, new LinearLayout.LayoutParams(0, -2, 1));
        }
        layout.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));
        gameView = new OriGramGameView(this, scene);
        gameView.setContentDescription(text("cvs_board_hint"));
        layout.addView(gameView, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView hint = new TextView(this);
        hint.setText(text("cvs_board_hint"));
        hint.setGravity(Gravity.CENTER);
        hint.setTextColor(0xffaeb9c4);
        hint.setTextSize(13);
        hint.setPadding(0, 0, 0, 8);
        layout.addView(hint, new LinearLayout.LayoutParams(-1, -2));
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
        if (account < 0 || !CvsRoster.accountValid(account) || (realRoster && !CvsRoster.realAllowed(account))) {
            finish();
            return;
        }
        resumed = true;
        refreshRunning();
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && (account < 0 || !CvsRoster.accountValid(account)
                || (realRoster && !CvsRoster.realAllowed(account)))) {
            finish();
            return;
        }
        refreshRunning();
    }

    @Override protected void onPause() {
        resumed = false;
        refreshRunning();
        super.onPause();
    }

    @Override protected void onStop() {
        // Do not leave a real-chat roster or a passcode-protected task behind.
        if (realRoster || !android.text.TextUtils.isEmpty(SharedConfig.passcodeHash)) finish();
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (gameView != null) gameView.setRunning(false);
        super.onDestroy();
    }
}
