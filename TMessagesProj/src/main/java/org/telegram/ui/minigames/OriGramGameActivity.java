package org.telegram.ui.minigames;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import java.util.ArrayList;
import java.util.Random;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.SeekBar;

import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.OriGramResourceManager;

/** Private local game host. Real roster is ephemeral and disabled with app passcode. */
public final class OriGramGameActivity extends Activity {
    private OriGramGameView gameView;
    private CvsAudio audio;
    private OriGramResourceManager resourceManager;
    private Button pauseButton;
    private SharedPreferences soundPrefs;
    private int effectsVolume,musicVolume;
    private boolean resumed;
    private boolean manuallyPaused;
    private boolean finishedBattle;

    private int account;
    private boolean realRoster;
    private FrameLayout root;
    private CvsStoryProgress storyProgress;
    private CvsStoryLevel activeStory;
    private boolean storyRoster, portraitBattle;
    private enum Screen { MENU, CAMPAIGN, ROSTER, COLLECTION, BATTLE }
    private Screen screen=Screen.MENU;

    public static void open(Activity activity, int account) {
        if (!CvsRoster.accountValid(account)) return;
        Intent intent = new Intent(activity, OriGramGameActivity.class);
        intent.putExtra("account", account);
        activity.startActivity(intent);
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private void battleButton(Button button){
        android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xff26353a);bg.setCornerRadius(dp(11));
        bg.setStroke(dp(1),0xff3e5055);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x33ffffff),bg,null));
        button.setTextColor(0xffe6edf0);button.setMinWidth(0);button.setMinHeight(0);
        button.setMinimumWidth(0);button.setMinimumHeight(0);button.setPadding(0,0,0,0);
        button.setGravity(Gravity.CENTER);button.setIncludeFontPadding(false);
        button.setAllCaps(false);button.setStateListAnimator(null);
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
        storyProgress=new CvsStoryProgress(account);
        // Never restore peer identities or a roster from Bundle/Intent.
        manuallyPaused = false;
        root = new FrameLayout(this);
        root.setBackgroundColor(0xff14191e);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        // No real-chat roster is loaded until the test battle is selected.
        soundPrefs=getSharedPreferences("origram_cvs_audio",MODE_PRIVATE);
        effectsVolume=Math.max(0,Math.min(100,soundPrefs.getInt("effects",65)));
        musicVolume=Math.max(0,Math.min(100,soundPrefs.getInt("music",42)));
        audio=new CvsAudio(this);
        audio.setVolume(effectsVolume/100f);
        audio.setMusicVolume(musicVolume/100f);
        audio.setMusicLeveling(soundPrefs.getBoolean("music_leveling",true));
        audio.selectMusic(CvsMusic.Track.MENU);
        setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        setContentView(root);
        showMenu();
    }

    private boolean validAccount() {
        return CvsRoster.accountValid(account) && (!realRoster || CvsRoster.realAllowed(account));
    }

    private void clearScreen(Screen next) {
        if(gameView!=null)gameView.setRunning(false);
        gameView=null;pauseButton=null;
        root.removeAllViews();
        manuallyPaused=false;finishedBattle=false;
        screen=next;
        activeStory=null;storyRoster=false;
        if(next==Screen.MENU || next==Screen.CAMPAIGN)realRoster=false;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        if(audio!=null)audio.selectMusic(CvsMusic.Track.MENU);
    }

    private void showMenu() {
        if(!validAccount()){finish();return;}
        clearScreen(Screen.MENU);
        root.addView(new CvsMenuView(this,null,this::finish,this::showAudioSettings,
                this::showTestRoster,this::showCampaign,null,this::startStoryLevel,this::showCollection,()->showTestRoster(true)),new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();refreshRunning();
    }

    private void showCampaign(CvsCampaign campaign) {
        if(!validAccount()){finish();return;}
        clearScreen(Screen.CAMPAIGN);
        root.addView(new CvsMenuView(this,campaign,this::showMenu,this::showAudioSettings,
                this::showTestRoster,this::showCampaign,storyProgress.load(campaign),this::startStoryLevel,this::showCollection,()->showTestRoster(true)),new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();refreshRunning();
    }

    private void showCollection() {
        if(isFinishing() || !validAccount()){finish();return;}
        CvsRoster.Fighter[] fighters=storyProgress.collection(this);
        if(fighters==null) {
            new android.app.AlertDialog.Builder(this).setMessage(text("cvs_story_save_error"))
                    .setPositiveButton(android.R.string.ok,null).show();
            return;
        }
        clearScreen(Screen.COLLECTION);
        realRoster=false;
        for(CvsRoster.Fighter fighter:fighters)realRoster|=fighter.real;
        root.addView(new CvsCollectionView(this,fighters,()->showCampaign(CvsCampaign.CHATS),
                this::showAudioSettings,this::confirmReroll),new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();refreshRunning();
    }

    private void confirmReroll(CvsRoster.Role role) {
        if(isFinishing() || screen!=Screen.COLLECTION || !validAccount())return;
        new android.app.AlertDialog.Builder(this)
                .setTitle(text("pvs_reroll"))
                .setMessage(text("pvs_reroll_confirm"))
                .setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(text("pvs_reroll"),(d,w)->{
                    if(isFinishing() || screen!=Screen.COLLECTION || !validAccount())return;
                    if(storyProgress.reroll(role))showCollection();
                    else new android.app.AlertDialog.Builder(this).setMessage(text("pvs_reroll_error"))
                            .setPositiveButton(android.R.string.ok,null).show();
                }).show();
    }

    private void startStoryLevel(CvsStoryLevel story) {
        if(!validAccount()){finish();return;}
        CvsCampaignProgress progress=storyProgress.load(CvsCampaign.CHATS);
        if(!story.available(progress))return;
        if(CvsGuideScript.shouldBrief(story,progress))showBriefing(story,0);
        else prepareStoryTeam(story);
    }

    private void showBriefing(CvsStoryLevel story,int page) {
        if(isFinishing() || !validAccount() || screen!=Screen.CAMPAIGN)return;
        String key=CvsGuideScript.page(story,page);
        if(key==null){prepareStoryTeam(story);return;}
        int count=CvsGuideScript.pageCount(story);
        boolean last=page+1==count;
        new android.app.AlertDialog.Builder(this)
                .setTitle(text("cvs_guide_pasha")+" · "+(page+1)+"/"+count)
                .setMessage(text(key))
                .setNegativeButton(android.R.string.cancel,null)
                .setNeutralButton(text("pvs_guide_skip"),(d,w)->prepareStoryTeam(story))
                .setPositiveButton(text(last?"pvs_guide_start":"pvs_guide_next"),(d,w)->{
                    if(last)prepareStoryTeam(story);
                    else showBriefing(story,page+1);
                }).show();
    }

    private void prepareStoryTeam(CvsStoryLevel story) {
        if(isFinishing() || !validAccount() || screen!=Screen.CAMPAIGN)return;
        CvsRoster.Fighter[] team=storyProgress.prepare(this,story);
        if(team==null) {
            new android.app.AlertDialog.Builder(this).setMessage(text("cvs_story_save_error"))
                    .setPositiveButton(android.R.string.ok,null).show();
            return;
        }
        if(team.length>CvsRoster.TEAM_SIZE) {
            clearScreen(Screen.ROSTER);
            storyRoster=true;
            realRoster=false;
            for(CvsRoster.Fighter fighter:team)realRoster|=fighter.real;
            ArrayList<CvsRoster.Fighter> candidates=new ArrayList<>(java.util.Arrays.asList(team));
            root.addView(new CvsRosterPicker(this,candidates,()->showCampaign(CvsCampaign.CHATS),
                    this::showAudioSettings,chosen->startBattle(chosen,story),true),
                    new FrameLayout.LayoutParams(-1,-1));
            root.requestApplyInsets();refreshRunning();
        } else {
            realRoster=false;
            for(CvsRoster.Fighter fighter:team)realRoster|=fighter.real;
            startBattle(team,story);
        }
    }

    private void showTestRoster(){showTestRoster(false);}
    private void showTestRoster(boolean portrait) {
        if(!validAccount()){finish();return;}
        clearScreen(Screen.ROSTER);
        realRoster=false;
        ArrayList<CvsRoster.Fighter> roster=CvsRoster.create(this,account,new Random());
        for(CvsRoster.Fighter fighter:roster)realRoster|=fighter.real;
        root.addView(new CvsRosterPicker(this,roster,this::showMenu,this::showAudioSettings,chosen->startBattle(chosen,null,portrait)),
                new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();refreshRunning();
    }

    private void returnFromBattle() {
        if(activeStory!=null)showCampaign(CvsCampaign.CHATS);
        else showMenu();
    }
    private void leaveBattle() {
        if(finishedBattle){returnFromBattle();return;}
        new android.app.AlertDialog.Builder(this)
                .setTitle(text("cvs_leave_battle"))
                .setMessage(text(activeStory==null?"cvs_leave_battle_desc":"cvs_story_leave_desc"))
                .setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(text(activeStory==null?"cvs_menu_back":"cvs_story_levels"),(d,w)->returnFromBattle())
                .show();
    }

    @Override public void onBackPressed() {
        if(screen==Screen.BATTLE) {
            if(gameView!=null && gameView.cancelDrag())return;
            leaveBattle();
        }
        else if(screen==Screen.COLLECTION || (screen==Screen.ROSTER && storyRoster))showCampaign(CvsCampaign.CHATS);
        else if(screen!=Screen.MENU)showMenu();
        else super.onBackPressed();
    }

    private void startBattle(CvsRoster.Fighter[] team) { startBattle(team,null); }
    private void startBattle(CvsRoster.Fighter[] team,CvsStoryLevel story) {startBattle(team,story,false);}
    private void startBattle(CvsRoster.Fighter[] team,CvsStoryLevel story,boolean portrait) {
        if (!CvsRoster.accountValid(account) || (realRoster && !CvsRoster.realAllowed(account))) {
            finish();
            return;
        }
        if (gameView != null) gameView.setRunning(false);
        if(audio!=null) audio.selectMusic(CvsMusic.Track.BATTLE);
        manuallyPaused = false;
        finishedBattle = false;
        screen=Screen.BATTLE;
        activeStory=story;portraitBattle=portrait && story==null;
        setRequestedOrientation(portraitBattle?ActivityInfo.SCREEN_ORIENTATION_PORTRAIT:ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        root.removeAllViews();
        CvsBoardScene scene = new CvsBoardScene(team,story,portraitBattle);
        scene.setAudio(audio);
        gameView = new OriGramGameView(this, scene);
        gameView.setContentDescription(text("cvs_battle_hint"));
        root.addView(gameView,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(5),dp(2),dp(5),0);
        root.addView(layout,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
        layout.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,orr,ob) -> {
            scene.setHudHeight(b-t);
            if(gameView!=null)gameView.invalidate();
        });
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        header.setGravity(Gravity.CENTER_VERTICAL);
        Button exit = new Button(this);
        exit.setText("‹");
        exit.setTextSize(26);
        if(portraitBattle)battleButton(exit);
        exit.setContentDescription(text("minigames_exit"));
        exit.setOnClickListener(v -> leaveBattle());
        header.addView(exit, new LinearLayout.LayoutParams(dp(40), dp(42)));
        CvsDeckView deck = new CvsDeckView(this, team, scene::setActiveFighter,portraitBattle);
        if(!portraitBattle)header.addView(deck, new LinearLayout.LayoutParams(0, dp(54), 1));
        pauseButton = new Button(this);
        pauseButton.setTextSize(20);
        if(portraitBattle)battleButton(pauseButton);
        pauseButton.setOnClickListener(v -> {
            manuallyPaused = !manuallyPaused;
            refreshRunning();
        });
        pauseButton.setOnLongClickListener(v -> { showAudioSettings();return true; });
        header.addView(pauseButton, new LinearLayout.LayoutParams(dp(40), dp(42)));
        if(!portraitBattle)layout.addView(header, new LinearLayout.LayoutParams(-1, -2));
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
        if(!portraitBattle)status.addView(score, new LinearLayout.LayoutParams(0, -1, 1));
        else header.addView(score,1,new LinearLayout.LayoutParams(0,dp(42),1));
        Button soundSettings=new Button(this);
        soundSettings.setText("♫");
        soundSettings.setTextSize(17);
        if(portraitBattle)battleButton(soundSettings);
        soundSettings.setContentDescription(text("cvs_audio_settings"));
        soundSettings.setOnClickListener(v -> showAudioSettings());
        status.addView(soundSettings,new LinearLayout.LayoutParams(dp(44),-1));
        Button remove = new Button(this);
        remove.setAllCaps(false);
        remove.setText("⌫");
        if(portraitBattle)battleButton(remove);
        remove.setContentDescription(text("cvs_remove"));
        remove.setOnClickListener(v -> {
            scene.setRemoving(!scene.isRemoving());
        });
        remove.setAlpha(.65f);
        status.addView(remove, new LinearLayout.LayoutParams(dp(44), -1));
        if(portraitBattle) {
            layout.addView(header,new LinearLayout.LayoutParams(-1,dp(42)));
            LinearLayout bottom=new LinearLayout(this);
            bottom.setOrientation(LinearLayout.VERTICAL);
            bottom.setPadding(dp(4),0,dp(4),dp(4));
            bottom.setBackgroundColor(0xff192328);
            // Star counter and utility buttons stay directly above the cards.
            View spacer=new View(this);
            status.addView(spacer,1,new LinearLayout.LayoutParams(0,1,1));
            bottom.addView(status,new LinearLayout.LayoutParams(-1,dp(36)));
            bottom.addView(deck,new LinearLayout.LayoutParams(-1,dp(64)));
            root.addView(bottom,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
            bottom.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,orr,ob)->{
                scene.setBottomHudHeight(b-t);
                if(gameView!=null)gameView.invalidate();
            });
        } else layout.addView(status, new LinearLayout.LayoutParams(-1, dp(24)));
        final int[] shown = {-1, -1, -1, -1, -1, -1, -1};
        scene.setOnChanged(() -> {
            CvsBattleModel battle = scene.battle;
            if (shown[0] != battle.balance) {
                shown[0] = battle.balance;
                stars.setText("★ " + battle.balance);
            }
            CvsLevel level = battle.level;
            int seconds = level.wave==0 && level.preparing && !level.bossStarted ? (int) Math.ceil(Math.max(0, level.timer)) : -1;
            int phase = level.bossStarted ? 1 : 0;
            if(phase==1 && shown[5]!=1 && audio!=null) audio.selectMusic(CvsMusic.Track.BOSS);
            if (shown[1] != battle.kills || shown[2] != battle.breaches
                    || shown[3] != level.wave || shown[4] != seconds || shown[5] != phase || shown[6] != level.cleared) {
                shown[1] = battle.kills; shown[2] = battle.breaches;
                shown[3] = level.wave; shown[4] = seconds; shown[5] = phase; shown[6] = level.cleared;
                String preparing=seconds>=0?text("cvs_prepare")+" · "+seconds+"s  ·  ":"";
                score.setText(preparing+text("cvs_kills")+": "+battle.kills);
            }
            deck.updateBattle(battle);
            deck.setActive(scene.activeFighter());
            remove.setAlpha(scene.isRemoving() ? 1f : .65f);
            if (!battle.running() && !finishedBattle) {
                finishedBattle = true;
                refreshRunning();
                showResult(team, battle,story);
            }
        });
        stars.setText("★ " + scene.battle.balance);
        deck.updateBattle(scene.battle);
        final OriGramGameView boardView=gameView;
        deck.setDragListener(new CvsDeckView.DragListener() {
            private final int[] location=new int[2];
            @Override public boolean begin(int index) {
                return boardView.isRunning() && scene.beginDrag(index);
            }
            @Override public void move(float rawX,float rawY) {
                if(!boardView.isRunning()){scene.cancelDrag();return;}
                boardView.getLocationOnScreen(location);
                scene.moveDrag(rawX-location[0],rawY-location[1],boardView.getWidth(),boardView.getHeight());
                boardView.invalidate();
            }
            @Override public void finish(float rawX,float rawY) {
                if(!boardView.isRunning()){scene.cancelDrag();return;}
                boardView.getLocationOnScreen(location);
                scene.finishDrag(rawX-location[0],rawY-location[1],boardView.getWidth(),boardView.getHeight());
                boardView.invalidate();
            }
            @Override public void cancel() { scene.cancelDrag();boardView.invalidate(); }
        });
        CvsStarFlightView flights=new CvsStarFlightView(this,gameView,stars);
        root.addView(flights,new FrameLayout.LayoutParams(-1,-1));
        scene.setStarFlights(flights);
        root.requestApplyInsets();
        refreshRunning();
    }

    private void showAudioSettings() {
        if(isFinishing() || audio==null)return;
        LinearLayout content=new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(24),dp(12),dp(24),dp(4));
        addAudioSlider(content,"cvs_music_volume",true);
        addAudioSlider(content,"cvs_effect_volume",false);
        android.widget.CheckBox leveling=new android.widget.CheckBox(this);
        leveling.setText(text("pvs_music_leveling"));
        leveling.setChecked(soundPrefs.getBoolean("music_leveling",true));
        leveling.setOnCheckedChangeListener((v,checked)->{
            soundPrefs.edit().putBoolean("music_leveling",checked).apply();
            if(audio!=null)audio.setMusicLeveling(checked);
        });
        content.addView(leveling,new LinearLayout.LayoutParams(-1,-2));
        TextView diagnostic=new TextView(this);
        diagnostic.setTextSize(12);diagnostic.setTextIsSelectable(true);
        diagnostic.setPadding(0,dp(8),0,dp(6));
        content.addView(diagnostic,new LinearLayout.LayoutParams(-1,-2));
        Button retry=new Button(this);
        retry.setAllCaps(false);retry.setText(text("pvs_music_retry"));
        retry.setOnClickListener(v->{if(audio!=null){audio.retryMusic();diagnostic.setText(audio.musicDiagnostics());}});
        content.addView(retry,new LinearLayout.LayoutParams(-1,dp(44)));
        if(screen!=Screen.BATTLE){
            if(resourceManager==null)resourceManager=new OriGramResourceManager(this,account);
            TextView resources=new TextView(this);
            resources.setTextSize(12);resources.setGravity(Gravity.CENTER);
            resources.setText("@"+OriGramResourceManager.CHANNEL);
            Button download=new Button(this);
            download.setAllCaps(false);download.setText(text("pvs_music_download"));
            download.setOnClickListener(v->{
                if(resourceManager.running()){resourceManager.cancel();return;}
                resourceManager.start((status,working)->{
                    resources.setText(status);
                    download.setText(text(working?"pvs_music_cancel":"pvs_music_download"));
                    if(!working&&status.startsWith("UPDATED ")&&audio!=null)audio.retryMusic();
                });
            });
            content.addView(resources,new LinearLayout.LayoutParams(-1,-2));
            content.addView(download,new LinearLayout.LayoutParams(-1,dp(44)));
        }
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this)
                .setTitle(text("cvs_audio_settings"))
                .setView(content)
                .setNeutralButton(text("cvs_audio_credits"),(d,w)->showAudioCredits())
                .setPositiveButton(android.R.string.ok,null).create();
        android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
        Runnable refresh=new Runnable(){
            @Override public void run(){
                if(!dialog.isShowing()||audio==null)return;
                diagnostic.setText(audio.musicDiagnostics());
                handler.postDelayed(this,700);
            }
        };
        dialog.setOnDismissListener(d->{
            handler.removeCallbacks(refresh);
            if(resourceManager!=null)resourceManager.cancel();
        });
        dialog.show();refresh.run();
    }

    private void addAudioSlider(LinearLayout content,String key,boolean music) {
        TextView title=new TextView(this);
        title.setGravity(Gravity.CENTER);
        int value=music?musicVolume:effectsVolume;
        title.setText(text(key)+" · "+value+"%");
        content.addView(title,new LinearLayout.LayoutParams(-1,-2));
        SeekBar slider=new SeekBar(this);
        slider.setMax(100);slider.setProgress(value);
        slider.setContentDescription(text(key));
        content.addView(slider,new LinearLayout.LayoutParams(-1,dp(48)));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar,int progress,boolean user) {
                if(!user)return;
                title.setText(text(key)+" · "+progress+"%");
                if(music) {
                    musicVolume=progress;
                    if(audio!=null)audio.setMusicVolume(progress/100f);
                } else {
                    effectsVolume=progress;
                    if(audio!=null)audio.setVolume(progress/100f);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {
                soundPrefs.edit().putInt(music?"music":"effects",bar.getProgress()).apply();
            }
        });
    }

    private void showAudioCredits() {
        if(isFinishing())return;
        StringBuilder credits=new StringBuilder("Kenney — CC0 1.0\nhttps://kenney.nl\nhttps://creativecommons.org/publicdomain/zero/1.0/\n");
        try(java.io.InputStream in=getAssets().open("origram/cvs/music/credits.txt");
            java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8))) {
            String line;int count=0;
            while((line=reader.readLine())!=null && count++<200)credits.append('\n').append(line);
        } catch(java.io.IOException ignored) {}
        credits.append(OriGramResourceManager.credits(this));
        String value=credits.toString();
        new android.app.AlertDialog.Builder(this).setTitle(text("cvs_audio_credits"))
                .setMessage(value)
                .setNeutralButton(android.R.string.copy,(d,w)->{
                    android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                    if(clipboard!=null)clipboard.setPrimaryClip(android.content.ClipData.newPlainText("CvS audio credits",value));
                })
                .setPositiveButton(android.R.string.ok,null).show();
    }

    private void showResult(CvsRoster.Fighter[] team, CvsBattleModel battle,CvsStoryLevel story) {
        if (isFinishing()) return;
        boolean won = battle.level.result == CvsLevel.Result.WON;
        String message=text("cvs_kills")+": "+battle.kills;
        if(won && story!=null) {
            CvsCampaignProgress before=storyProgress.load(CvsCampaign.CHATS);
            boolean saved=storyProgress.win(story);
            if(!saved)message+="\n"+text("cvs_story_save_error");
            else if(before!=null && before.completed<story.number) {
                CvsCampaignProgress after=storyProgress.load(CvsCampaign.CHATS);
                if(after!=null) {
                    message+="\n+"+(after.coins-before.coins)+" "+text("cvs_story_coins")
                        +"\n"+text("cvs_story_unlocked")+": "+text("cvs_class_"+story.rewardClass.toLowerCase(java.util.Locale.ROOT));
                    String line=CvsGuideScript.victory(story);
                    if(line!=null)message+="\n\n"+text("cvs_guide_pasha")+": "+text(line);
                }
            }
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(text(won ? "cvs_win" : "cvs_loss"))
                .setMessage(message)
                .setPositiveButton(text("cvs_retry"), (dialog, which) -> startBattle(team,story,portraitBattle))
                .setNegativeButton(text(story==null?"cvs_menu_back":"cvs_story_levels"), (dialog, which) -> returnFromBattle())
                .setCancelable(false)
                .show();
    }

    private void refreshRunning() {
        boolean running=resumed && hasWindowFocus() && !manuallyPaused && !finishedBattle && !isFinishing();
        if(gameView!=null)gameView.setRunning(running);
        if(audio!=null){
            audio.setEffectsAllowed(running);
            // A settings/briefing dialog steals window focus but not the foreground Activity.
            audio.setRunning(resumed && !isFinishing() && !manuallyPaused && !finishedBattle);
        }
        if(pauseButton!=null) {
            pauseButton.setText(manuallyPaused ? "▶" : "Ⅱ");
            pauseButton.setContentDescription(text(manuallyPaused ? "minigames_resume" : "minigames_pause"));
        }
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
        if(hasFocus && audio!=null)audio.retryFocusIfNeeded();
    }

    @Override protected void onPause() {
        resumed = false;
        if(resourceManager!=null)resourceManager.cancel();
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
        if(resourceManager!=null){resourceManager.cancel();resourceManager=null;}
        if(audio!=null) { audio.close(); audio=null; }
        super.onDestroy();
    }
}
