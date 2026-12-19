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
    private CvsAudio audio;
    private Button pauseButton;
    private boolean resumed;
    private boolean manuallyPaused;
    private boolean finishedBattle;

    private int account;
    private boolean realRoster;
    private FrameLayout root;

    public static void open(Activity activity, int account) {
        if (!CvsRoster.accountValid(account)) return;
        Intent intent = new Intent(activity, OriGramGameActivity.class);
        intent.putExtra("account", account);
        activity.startActivity(intent);
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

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
        if (gameView != null) gameView.setRunning(false);
        if (audio != null) audio.close();
        audio = new CvsAudio(this);
        setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        manuallyPaused = false;
        finishedBattle = false;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        root.removeAllViews();
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        root.addView(layout, new FrameLayout.LayoutParams(-1, -1));
        CvsBoardScene scene = new CvsBoardScene(team);
        scene.setAudio(audio);
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        header.setGravity(Gravity.CENTER_VERTICAL);
        Button exit = new Button(this);
        exit.setText("‹");
        exit.setTextSize(26);
        exit.setContentDescription(text("minigames_exit"));
        exit.setOnClickListener(v -> finish());
        header.addView(exit, new LinearLayout.LayoutParams(dp(48), dp(48)));
        CvsDeckView deck = new CvsDeckView(this, team, scene::setActiveFighter);
        header.addView(deck, new LinearLayout.LayoutParams(0, dp(80), 1));
        pauseButton = new Button(this);
        pauseButton.setTextSize(20);
        pauseButton.setOnClickListener(v -> {
            manuallyPaused = !manuallyPaused;
            refreshRunning();
        });
        header.addView(pauseButton, new LinearLayout.LayoutParams(dp(48), dp(48)));
        layout.addView(header, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout status = new LinearLayout(this);
        status.setOrientation(LinearLayout.HORIZONTAL);
        status.setGravity(Gravity.CENTER_VERTICAL);
        status.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        TextView stars = new TextView(this);
        stars.setTextColor(0xffffd477);
        stars.setGravity(Gravity.CENTER);
        stars.setTextSize(15);
        status.addView(stars, new LinearLayout.LayoutParams(dp(85), -1));
        TextView score = new TextView(this);
        score.setGravity(Gravity.CENTER);
        score.setTextColor(0xffaeb9c4);
        score.setTextSize(12);
        status.addView(score, new LinearLayout.LayoutParams(0, -1, 1));
        Button remove = new Button(this);
        remove.setAllCaps(false);
        remove.setText(text("cvs_remove"));
        remove.setOnClickListener(v -> {
            scene.setRemoving(!scene.isRemoving());
        });
        remove.setAlpha(.65f);
        status.addView(remove, new LinearLayout.LayoutParams(dp(85), -1));
        layout.addView(status, new LinearLayout.LayoutParams(-1, dp(36)));
        final int[] shown = {-1, -1, -1, -1, -1, -1, -1};
        scene.setOnChanged(() -> {
            CvsBattleModel battle = scene.battle;
            if (shown[0] != battle.balance) {
                shown[0] = battle.balance;
                stars.setText("★ " + battle.balance);
            }
            CvsLevel level = battle.level;
            int seconds = level.preparing && !level.bossStarted ? (int) Math.ceil(Math.max(0, level.timer)) : -1;
            int phase = level.bossStarted ? 1 : 0;
            if (shown[1] != battle.kills || shown[2] != battle.breaches
                    || shown[3] != level.wave || shown[4] != seconds || shown[5] != phase || shown[6] != level.cleared) {
                shown[1] = battle.kills; shown[2] = battle.breaches;
                shown[3] = level.wave; shown[4] = seconds; shown[5] = phase; shown[6] = level.cleared;
                String wave = level.bossStarted ? CvsBossState.DISPLAY_NAME : level.wave == 0 ? text("cvs_prepare")
                        : text("cvs_wave") + " " + level.wave + "/" + CvsLevel.WAVES;
                score.setText(wave + (seconds >= 0 ? " · " + seconds + "s" : "")
                        + (level.bossStarted ? "" : "  ·  " + level.cleared + "/" + CvsLevel.WAVES)
                        + "  ·  " + text("cvs_kills") + ": " + battle.kills);
            }
            deck.updateBattle(battle);
            deck.setActive(scene.activeFighter());
            remove.setAlpha(scene.isRemoving() ? 1f : .65f);
            if (!battle.running() && !finishedBattle) {
                finishedBattle = true;
                refreshRunning();
                showResult(team, battle);
            }
        });
        stars.setText("★ " + scene.battle.balance);
        deck.updateBattle(scene.battle);
        gameView = new OriGramGameView(this, scene);
        gameView.setContentDescription(text("cvs_battle_hint"));
        layout.addView(gameView, new LinearLayout.LayoutParams(-1, 0, 1));
        CvsStarFlightView flights=new CvsStarFlightView(this,gameView,stars);
        root.addView(flights,new FrameLayout.LayoutParams(-1,-1));
        scene.setStarFlights(flights);
        root.requestApplyInsets();
        refreshRunning();
    }

    private void showResult(CvsRoster.Fighter[] team, CvsBattleModel battle) {
        if (isFinishing()) return;
        boolean won = battle.level.result == CvsLevel.Result.WON;
        new android.app.AlertDialog.Builder(this)
                .setTitle(text(won ? "cvs_win" : "cvs_loss"))
                .setMessage(text("cvs_kills") + ": " + battle.kills)
                .setPositiveButton(text("cvs_retry"), (dialog, which) -> startBattle(team))
                .setNegativeButton(text("minigames_exit"), (dialog, which) -> finish())
                .setCancelable(false)
                .show();
    }

    private void refreshRunning() {
        if (gameView == null) return;
        boolean running=resumed && hasWindowFocus() && !manuallyPaused && !finishedBattle && !isFinishing();
        gameView.setRunning(running);
        if(audio!=null) audio.setRunning(running);
        pauseButton.setText(manuallyPaused ? "▶" : "Ⅱ");
        pauseButton.setContentDescription(text(manuallyPaused ? "minigames_resume" : "minigames_pause"));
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
        if(audio!=null) { audio.close(); audio=null; }
        super.onDestroy();
    }
}
