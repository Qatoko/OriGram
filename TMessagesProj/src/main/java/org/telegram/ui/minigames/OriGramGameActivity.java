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
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.OriGramMusicCatalog;
import org.telegram.messenger.OriGramMusicCatalog.Song;
import org.telegram.messenger.OriGramResourceManager;

/** Private local game host. Real roster is ephemeral and disabled with app passcode. */
public final class OriGramGameActivity extends Activity {
    private OriGramGameView gameView;
    private CvsAudio audio;
    private OriGramResourceManager resourceManager;
    private CvsHudButton pauseButton;
    private final CvsAbilityButton[] powers=new CvsAbilityButton[4];
    private SharedPreferences soundPrefs;
    private int effectsVolume,musicVolume;
    private boolean resumed;
    private CvsLoading loading;
    private int preparation;
    private void cancelPreparation(){
        preparation++;
        if(loading!=null){
            root.removeView(loading);loading=null;
            if(resourceManager!=null)resourceManager.cancel();
        }
    }

    private void prepareBattle(CvsCampaign side,CvsMusic.Track theme,CvsLevel level,CvsBattleModel.Kind[] team,int seed,Runnable start){
        if(loading!=null||isFinishing()||audio==null)return;
        if(!validAccount()){finish();return;}
        int ticket=++preparation;
        loading=new CvsLoading(this,side);
        root.addView(loading,new FrameLayout.LayoutParams(-1,-1));
        java.util.EnumSet<CvsSoundCue> cues=CvsLoadout.effects(level,team,seed);
        audio.ready(cues);
        if(resourceManager==null)resourceManager=new OriGramResourceManager(this,account);
        long now=android.os.SystemClock.elapsedRealtime();
        class Pending implements Runnable {
            boolean musicReady;
            void scan(boolean fetch){
                org.telegram.messenger.Utilities.globalQueue.postRunnable(()->{
                    java.util.Set<Song> local=new java.util.LinkedHashSet<>();
                    for(Song song:OriGramMusicCatalog.ALL)
                        if(OriGramResourceManager.localMusic(getApplicationContext(),song)!=null)local.add(song);
                    java.util.Set<Song> needed=CvsLoadout.songs(theme.file,level!=null&&level.requiresBoss,seed,local);
                    runOnUiThread(()->{
                        if(ticket!=preparation||isFinishing()||audio==null||musicReady)return;
                        if(fetch&&!needed.isEmpty()&&online()&&!resourceManager.running()){
                            resourceManager.prepare(needed,(status,running)->{
                                if(!running&&ticket==preparation)scan(false);
                            });
                        }else{
                            audio.installed(local);musicReady=true;
                        }
                    });
                });
            }
            boolean online(){
                return org.telegram.tgnet.ConnectionsManager.getInstance(account).getConnectionState()
                        ==org.telegram.tgnet.ConnectionsManager.ConnectionStateConnected;
            }
            public void run(){
                if(ticket!=preparation||loading==null||audio==null||isFinishing())return;
                if(!validAccount()){cancelPreparation();finish();return;}
                long elapsed=android.os.SystemClock.elapsedRealtime()-now;
                if(!musicReady&&resourceManager.running()&&(!online()||elapsed>15000))resourceManager.cancel();
                if(resumed&&(musicReady||elapsed>15500)&&(audio.ready(cues)||elapsed>4000)){
                    cancelPreparation();start.run();
                }else loading.postOnAnimation(this);
            }
        }
        Pending pending=new Pending();
        pending.musicReady=musicVolume==0||!pending.online();
        if(!pending.musicReady)pending.scan(true);
        pending.run();
    }
    private boolean manuallyPaused;
    private boolean finishedBattle;
    private CvsResultView resultView;
    private CvsCountdownView countdown;

    private int account=-1;
    private boolean observing;
    private Object backCallback;
    private final NotificationCenter.NotificationCenterDelegate accountListener=(id,source,args)->{
        if(id==NotificationCenter.appDidLogout||!validAccount()){
            resumed=false;
            if(resourceManager!=null)resourceManager.cancel();
            refreshRunning();
            finish();
        }
    };
    private boolean realRoster;
    private FrameLayout root;
    private CvsStoryProgress storyProgress;
    private CvsStoryLevel activeStory;
    private CvsLoot activeLoot;
    private boolean storyRoster;
    private enum Screen { MENU, CAMPAIGN, ROSTER, COLLECTION, SHOP, ARCADE, BATTLE }
    private int mode,raidMission;
    private CvsCampaign shopSide=CvsCampaign.CHATS;
    private Screen screen=Screen.MENU;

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
        NotificationCenter.getInstance(account).addObserver(accountListener,NotificationCenter.appDidLogout);
        NotificationCenter.getGlobalInstance().addObserver(accountListener,NotificationCenter.activeAccountChanged);
        observing=true;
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
        effectsVolume=Math.max(0,Math.min(100,soundPrefs.getInt("effects",CvsAudioBalance.DEFAULT_EFFECTS)));
        boolean calibrated=soundPrefs.getBoolean("mix_v2",false);
        if(!calibrated){
            musicVolume=soundPrefs.contains("music")?CvsAudioBalance.migrateMusic(soundPrefs.getInt("music",42))
                    :CvsAudioBalance.DEFAULT_MUSIC;
            soundPrefs.edit().putInt("music",musicVolume).putBoolean("mix_v2",true).apply();
        }else musicVolume=Math.max(0,Math.min(100,soundPrefs.getInt("music",CvsAudioBalance.DEFAULT_MUSIC)));
        audio=new CvsAudio(this);
        audio.setVolume(effectsVolume/100f);
        audio.setMusicVolume(musicVolume/100f);
        audio.setMusicLeveling(soundPrefs.getBoolean("music_leveling",true));
        audio.selectMusic(CvsMusic.Track.MENU);
        setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        setContentView(root);
        if(android.os.Build.VERSION.SDK_INT>=33){
            // Keep the system gesture inside the game's own screen stack.
            android.window.OnBackInvokedCallback callback=this::onBackPressed;
            backCallback=callback;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,callback);
            // Keep real roster images out of the system Recents snapshot, without
            // disabling screenshots or recordings while the player is in the game.
            setRecentsScreenshotEnabled(false);
        }
        showMenu();
    }

    private boolean validAccount() {
        return CvsRoster.accountValid(account) && (!realRoster || CvsRoster.realAllowed(account));
    }

    private void clearScreen(Screen next) {
        storyProgress.settle(activeLoot);activeLoot=null;
        cancelPreparation();
        if(gameView!=null)gameView.setRunning(false);
        gameView=null;pauseButton=null;resultView=null;countdown=null;java.util.Arrays.fill(powers,null);
        root.removeAllViews();
        manuallyPaused=false;finishedBattle=false;
        screen=next;mode=raidMission=0;
        activeStory=null;storyRoster=false;
        if(next==Screen.MENU || next==Screen.CAMPAIGN)realRoster=false;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        if(audio!=null)audio.selectMusic(next==Screen.SHOP?CvsMusic.Track.SHOP:CvsMusic.Track.MENU);
    }

    private void showMenu() {
        if(!validAccount()){finish();return;}
        clearScreen(Screen.MENU);
        root.addView(new CvsMenuView(this,null,this::finish,this::showAudioSettings,
                this::showTestRoster,this::showCampaign,null,this::startStoryLevel,this::showCollection,this::showShop,this::showModes,this::briefRaid),new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();refreshRunning();
    }

    private void showCampaign(CvsCampaign campaign) {
        if(!validAccount()){finish();return;}
        clearScreen(Screen.CAMPAIGN);shopSide=campaign;
        root.addView(new CvsMenuView(this,campaign,this::showMenu,this::showAudioSettings,
                this::showTestRoster,this::showCampaign,storyProgress.load(campaign),this::startStoryLevel,this::showCollection,this::showShop,this::showModes,this::briefRaid),new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();refreshRunning();
    }

    private void showModes(){
        if(!validAccount()){finish();return;}
        LinearLayout items=new LinearLayout(this);items.setOrientation(LinearLayout.VERTICAL);
        android.app.Dialog dialog=CvsGameDialog.content(this,text("pvs_modes"),items);
        if(dialog==null)return;
        for(int i=1;i<=5;i++){
            int choice=i;
            audioAction(items,text("pvs_mode_"+i),()->{
                dialog.dismiss();
                if(choice>=4)startArcade(0,choice);
                else startChallenge(choice);
            });
        }
    }

    private void startChallenge(int choice){
        if(!validAccount()){finish();return;}
        CvsRoster.Role[] roles={CvsRoster.Role.WRITER,CvsRoster.Role.BLOGGER,CvsRoster.Role.ADMIN,
                CvsRoster.Role.FLOODER,CvsRoster.Role.STICKER,CvsRoster.Role.REPOSTER};
        int count=choice==3?4:roles.length;
        CvsRoster.Fighter[] cats=new CvsRoster.Fighter[count];
        for(int i=0;i<count;i++){
            cats[i]=CvsRoster.resolveCampaignFighter(this,account,roles[i],"cat:"+(i+1));
            if(cats[i]==null){finish();return;}
        }
        mode=choice;
        startBattle(cats,null);
    }

    private void briefRaid(int mission){
        if(!validAccount()){finish();return;}
        CvsCampaignProgress progress=storyProgress.load(CvsCampaign.BOTS);
        if(progress==null||mission<1||mission>progress.completed+1||mission>CvsRaid.MISSIONS){showSaveError();return;}
        clearScreen(Screen.ROSTER);raidMission=mission;
        CvsRoster.Fighter[] defenders=raidDefenders();
        if(defenders==null){finish();return;}
        CvsRaidPicker picker=new CvsRaidPicker(this,new CvsRaid(mission,progress),defenders,
                ()->showCampaign(CvsCampaign.BOTS),this::showAudioSettings,deck->{
            if(screen!=Screen.ROSTER||raidMission!=mission||loading!=null)return;
            prepareBattle(CvsCampaign.BOTS,CvsMusic.Track.BATTLE,null,new CvsBattleModel.Kind[0],mission,
                    ()->startRaid(mission,defenders,deck));
        });
        root.addView(picker,new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();refreshRunning();
        if(mission>progress.completed)picker.post(()->{
            if(!picker.isAttachedToWindow()||screen!=Screen.ROSTER||raidMission!=mission||!validAccount())return;
            CvsGameDialog.showGuide(this,CvsCampaign.BOTS,text("cvs_guide_rkz"),text("pvs_orders_"+mission)+"\n\n"+text("pvs_raid_hint"),
                    0,0,0xffd4b28b,true,getString(android.R.string.ok),null,text("pvs_guide_skip"),null,null,null);
        });
    }

    private void exitArcade(){
        if(raidMission>0)showCampaign(CvsCampaign.BOTS);
        else {showMenu();showModes();}
    }

    private void startArcade(int mission,int choice){
        if(!validAccount()){finish();return;}
        if(mission>0){briefRaid(mission);return;}
        clearScreen(Screen.ARCADE);
        String title=text("pvs_mode_"+choice);
        if(audio!=null)audio.selectMusic(CvsMusic.Track.MINIGAME);
        root.addView(new CvsArcadeView(this,title,new CvsPackets(choice==5,System.nanoTime()),this::exitArcade,
                ()->{if(audio!=null)audio.play(CvsSoundCue.SELECT);},won->finishArcade(0,choice,won)),
                new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();refreshRunning();
    }
    private void finishArcade(int mission,int choice,boolean won){
        if(finishedBattle||isFinishing())return;
        if(!validAccount()){finish();return;}
        finishedBattle=true;refreshRunning();
        boolean saved=storyProgress.settle(activeLoot);
        String result=mission>0?text(won?"pvs_raid_win":"pvs_raid_hint"):text("pvs_mode_"+choice);
        if(saved&&won&&mission>0){
            CvsCampaignProgress before=storyProgress.load(CvsCampaign.BOTS);
            saved=storyProgress.winRaid(mission);
            CvsCampaignProgress after=storyProgress.load(CvsCampaign.BOTS);
            if(before!=null&&after!=null&&after.balance>before.balance)
                result+="\n"+text("pvs_eyes")+"  +"+(after.balance-before.balance);
        }
        showResultScreen(won,mission>0?CvsCampaign.BOTS:null,null,saved?result:text("cvs_story_save_error"),
                text("cvs_retry"),()->startArcade(mission,choice),
                text(mission>0?"cvs_story_levels":"pvs_modes"),this::exitArcade);
    }
    private CvsRoster.Fighter[] raidDefenders(){
        CvsRoster.Role[] roles={CvsRoster.Role.WRITER,CvsRoster.Role.ADMIN,CvsRoster.Role.MODERATOR,CvsRoster.Role.BLOGGER};
        CvsRoster.Fighter[] defenders=new CvsRoster.Fighter[roles.length];
        java.util.HashSet<String> taken=new java.util.HashSet<>();
        Random random=new Random();
        realRoster=false;
        for(int i=0;i<roles.length;i++){
            String identity=CvsRoster.pickCampaignIdentity(account,taken,random);
            if(identity==null)return null;
            taken.add(identity);
            defenders[i]=CvsRoster.resolveCampaignFighter(this,account,roles[i],identity);
            if(defenders[i]==null)return null;
            realRoster|=defenders[i].real;
        }
        return defenders;
    }
    private void startRaid(int mission,CvsRoster.Fighter[] defenders,int[] deck){
        if(!validAccount()){finish();return;}
        CvsCampaignProgress progress=storyProgress.load(CvsCampaign.BOTS);
        if(progress==null||mission>progress.completed+1){showCampaign(CvsCampaign.BOTS);return;}
        clearScreen(Screen.BATTLE);raidMission=mission;
        for(CvsRoster.Fighter defender:defenders)realRoster|=defender.real;
        CvsRaid raid=new CvsRaid(mission,progress);raid.setDeck(deck);activeLoot=raid.loot;
        audio.selectMusic(CvsMusic.Track.BATTLE);
        LinearLayout shell=new LinearLayout(this);shell.setOrientation(LinearLayout.VERTICAL);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER);
        CvsHudButton back=new CvsHudButton(this,CvsHudButton.Icon.BACK);
        back.setContentDescription(text("cvs_menu_back"));back.setOnClickListener(v->leaveBattle());
        header.addView(back,new LinearLayout.LayoutParams(dp(48),dp(52)));
        TextView status=new TextView(this);status.setGravity(Gravity.CENTER);status.setTextSize(13);status.setTextColor(0xffe6edf0);
        header.addView(status,new LinearLayout.LayoutParams(0,-2,1));
        pauseButton=new CvsHudButton(this,CvsHudButton.Icon.PAUSE);
        pauseButton.setOnClickListener(v->{manuallyPaused=!manuallyPaused;refreshRunning();});
        pauseButton.setOnLongClickListener(v->{showAudioSettings();return true;});
        header.addView(pauseButton,new LinearLayout.LayoutParams(dp(48),dp(52)));
        shell.addView(header,new LinearLayout.LayoutParams(-1,-2));
        CvsRaidScene scene=new CvsRaidScene(raid,defenders,status,audio,()->finishArcade(mission,0,raid.won));
        gameView=new OriGramGameView(this,scene);
        shell.addView(gameView,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout line=null,firstLine=null;
        int visible=0;
        int[] controls=java.util.Arrays.copyOf(deck,deck.length+2);
        controls[deck.length]=6;controls[deck.length+1]=7;
        for(int i:controls){
            if(i==6&&!raid.surge.owned()||i==7&&!raid.silence.owned())continue;
            if(visible++%3==0){
                line=new LinearLayout(this);shell.addView(line,new LinearLayout.LayoutParams(-1,-2));
                if(firstLine==null)firstLine=line;
            }
            int id=i;
            Button b=new Button(this);CvsHudButton.styleText(b);b.setTextSize(12);b.setPadding(dp(2),dp(4),dp(2),dp(4));
            if(i<6)CvsWifiArt.price(b,text("pvs_unit_"+i),CvsRaid.UNITS[i].cost);
            b.setOnClickListener(v->{if(gameView.isRunning())scene.select(id);});
            scene.buttons[i]=b;
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));
            line.addView(b,lp);
        }
        CvsHudButton remove=new CvsHudButton(this,CvsHudButton.Icon.ERASE);
        remove.setContentDescription(text("cvs_remove"));
        remove.setOnClickListener(v->{if(gameView!=null&&gameView.isRunning())scene.select(CvsRaidScene.REMOVE);});
        scene.removeButton=remove;
        if(firstLine!=null)firstLine.addView(remove,new LinearLayout.LayoutParams(dp(48),-1));
        scene.update();root.addView(shell,new FrameLayout.LayoutParams(-1,-1));
        beginCountdown(CvsCampaign.BOTS);
        root.requestApplyInsets();refreshRunning();
    }

    private void showShop(){
        if(isFinishing()||!validAccount()){finish();return;}
        CvsCampaignProgress progress=storyProgress.load(shopSide);
        if(progress==null){showSaveError();return;}
        clearScreen(Screen.SHOP);realRoster=false;
        root.addView(new CvsShopView(this,progress,()->showCampaign(shopSide),this::showAudioSettings,
                this::confirmPurchase),new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();refreshRunning();
    }
    private void confirmPurchase(CvsUpgrade upgrade,int expectedRank){
        if(isFinishing()||screen!=Screen.SHOP||!validAccount())return;
        CvsCampaignProgress current=storyProgress.load(shopSide);
        if(current==null||!current.canBuy(upgrade)||current.rank(upgrade)!=expectedRank){showShop();return;}
        String name=text(upgrade.title);
        CvsGameDialog.show(this,name,text(upgrade.description)+"\n\n"+text("pvs_shop_price")+": "+upgrade.price(expectedRank),
                0,0,0xff80cbb2,true,text("pvs_shop_buy"),()->{
                    if(isFinishing()||screen!=Screen.SHOP||!validAccount())return;
                    boolean bought=storyProgress.buy(upgrade,expectedRank);
                    showShop();
                    if(!bought)CvsGameDialog.show(this,name,text("pvs_shop_failed"),0,0,0xffe39b91,true,
                            getString(android.R.string.ok),null,null,null,null,null);
                },getString(android.R.string.cancel),null,null,null);
    }

    private void showCollection() {
        if(isFinishing() || !validAccount()){finish();return;}
        CvsRoster.Fighter[] fighters=storyProgress.collection(this);
        if(fighters==null) {
            showSaveError();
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
        CvsGameDialog.show(this,text("pvs_reroll"),text("pvs_reroll_confirm"),0,0,0xff80cbb2,true,
                text("pvs_reroll"),()->{
                    if(isFinishing() || screen!=Screen.COLLECTION || !validAccount())return;
                    if(storyProgress.reroll(role))showCollection();
                    else CvsGameDialog.show(this,text("pvs_reroll"),text("pvs_reroll_error"),0,0,0xffe39b91,true,
                            getString(android.R.string.ok),null,null,null,null,null);
                },getString(android.R.string.cancel),null,null,null);
    }

    private void startStoryLevel(CvsStoryLevel story) {
        if(!validAccount()){finish();return;}
        CvsCampaignProgress progress=storyProgress.load(CvsCampaign.CHATS);
        if(!story.available(progress))return;
        boolean brief=CvsGuideScript.shouldBrief(story,progress);
        prepareStoryTeam(story);
        if(brief&&screen==Screen.ROSTER){
            // Wait for the preview and cards to be laid out before showing the guide.
            View picker=root.getChildAt(0);
            picker.post(()->{if(picker.isAttachedToWindow()&&screen==Screen.ROSTER)showBriefing(story,0);});
        }
    }

    private void showBriefing(CvsStoryLevel story,int page) {
        if(isFinishing() || !validAccount() || screen!=Screen.ROSTER || !storyRoster)return;
        String key=CvsGuideScript.page(story,page);
        if(key==null)return;
        int count=CvsGuideScript.pageCount(story);
        boolean last=page+1==count;
        CvsGameDialog.showGuide(this,CvsCampaign.CHATS,text("cvs_guide_pasha"),text(key),page+1,count,0xff80cbb2,true,
                last?getString(android.R.string.ok):text("pvs_guide_next"),()->{
                    if(!last)showBriefing(story,page+1);
                },last?null:text("pvs_guide_skip"),null,null,null);
    }

    private void prepareStoryTeam(CvsStoryLevel story) {
        if(isFinishing() || !validAccount() || screen!=Screen.CAMPAIGN)return;
        CvsRoster.Fighter[] team=storyProgress.prepare(this,story);
        if(team==null) {
            showSaveError();
            return;
        }
        clearScreen(Screen.ROSTER);
        storyRoster=true;realRoster=false;
        for(CvsRoster.Fighter fighter:team)realRoster|=fighter.real;
        ArrayList<CvsRoster.Fighter> candidates=new ArrayList<>(java.util.Arrays.asList(team));
        root.addView(new CvsRosterPicker(this,candidates,()->showCampaign(CvsCampaign.CHATS),
                this::showAudioSettings,chosen->startBattle(chosen,story),story),new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();refreshRunning();
    }

    private void showTestRoster() {
        if(!validAccount()){finish();return;}
        clearScreen(Screen.ROSTER);
        realRoster=false;
        ArrayList<CvsRoster.Fighter> roster=CvsRoster.create(this,account,new Random());
        for(CvsRoster.Fighter fighter:roster)realRoster|=fighter.real;
        root.addView(new CvsRosterPicker(this,roster,this::showMenu,this::showAudioSettings,chosen->startBattle(chosen,null)),
                new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();refreshRunning();
    }

    private void returnFromBattle() {
        if(raidMission>0){exitArcade();return;}
        if(mode!=0){showMenu();if(!isFinishing())showModes();return;}
        if(activeStory!=null)showCampaign(CvsCampaign.CHATS);
        else showMenu();
    }
    private void leaveBattle() {
        if(finishedBattle){returnFromBattle();return;}
        CvsGameDialog.show(this,text("cvs_leave_battle"),
                text(activeStory==null?"cvs_leave_battle_desc":"cvs_story_leave_desc"),0,0,0xffd5b875,true,
                text(activeStory==null?"cvs_menu_back":"cvs_story_levels"),this::returnFromBattle,
                getString(android.R.string.cancel),null,null,null);
    }

    @Override public void onBackPressed() {
        if(isFinishing())return;
        if(loading!=null){
            cancelPreparation();
            if(screen==Screen.BATTLE&&finishedBattle&&resultView==null)returnFromBattle();
            return;
        }
        if(screen==Screen.BATTLE) {
            if(gameView!=null && gameView.cancelDrag()){gameView.invalidate();return;}
            leaveBattle();
        }
        else if(screen==Screen.ARCADE)exitArcade();
        else if(screen==Screen.SHOP)showCampaign(shopSide);
        else if(screen==Screen.ROSTER&&raidMission>0)showCampaign(CvsCampaign.BOTS);
        else if(screen==Screen.COLLECTION || (screen==Screen.ROSTER && storyRoster))showCampaign(CvsCampaign.CHATS);
        else if(screen!=Screen.MENU)showMenu();
        else finish();
    }

    private void startBattle(CvsRoster.Fighter[] team) { startBattle(team,null); }
    private void startBattle(CvsRoster.Fighter[] team,CvsStoryLevel story) {
        CvsMusic.Track theme=story==null||story.plan==null?CvsMusic.Track.BATTLE:
                story.number>=37?CvsMusic.Track.FINALE:CvsMusic.Track.valueOf(story.chapter());
        CvsBattleModel.Kind[] kinds=new CvsBattleModel.Kind[team.length];
        for(int i=0;i<team.length;i++)kinds[i]=CvsBattleModel.Kind.valueOf(team[i].role.name());
        prepareBattle(CvsCampaign.CHATS,theme,story==null?new CvsLevel(mode==0):new CvsLevel(story),kinds,
                story==null?mode:story.number,()->enterBattle(team,story,theme));
    }
    private void enterBattle(CvsRoster.Fighter[] team,CvsStoryLevel story,CvsMusic.Track theme) {
        if (!CvsRoster.accountValid(account) || (realRoster && !CvsRoster.realAllowed(account))) {
            finish();
            return;
        }
        CvsBattleUpgrades upgrades=CvsBattleUpgrades.NONE;
        if(story!=null){
            CvsCampaignProgress progress=storyProgress.load(CvsCampaign.CHATS);
            if(!story.available(progress)){showCampaign(CvsCampaign.CHATS);return;}
            upgrades=CvsBattleUpgrades.from(progress);
        }
        if (gameView != null) gameView.setRunning(false);
        if(audio!=null)audio.selectMusic(theme);
        manuallyPaused = false;
        finishedBattle = false;
        resultView=null;countdown=null;
        screen=Screen.BATTLE;
        activeStory=story;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        root.removeAllViews();
        CvsBoardScene scene = new CvsBoardScene(team,story,upgrades,mode);
        activeLoot=scene.battle.loot;
        scene.setAudio(audio);
        gameView = new OriGramGameView(this, scene);
        gameView.setContentDescription(text("cvs_battle_hint"));
        root.addView(gameView,new FrameLayout.LayoutParams(-1,-1));
        gameView.setScaleX(1.13f);gameView.setScaleY(1.13f);gameView.setTranslationY(dp(32));
        gameView.animate().scaleX(1).scaleY(1).translationY(0).setDuration(320).start();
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
        CvsHudButton exit = new CvsHudButton(this,CvsHudButton.Icon.BACK);
        exit.setContentDescription(text("minigames_exit"));
        exit.setOnClickListener(v -> leaveBattle());
        header.addView(exit, new LinearLayout.LayoutParams(dp(40), dp(42)));
        CvsDeckView deck = new CvsDeckView(this, team, scene::setActiveFighter);
        pauseButton = new CvsHudButton(this,CvsHudButton.Icon.PAUSE);
        pauseButton.setOnClickListener(v -> {
            manuallyPaused = !manuallyPaused;
            refreshRunning();
        });
        pauseButton.setOnLongClickListener(v -> { showAudioSettings();return true; });
        header.addView(pauseButton, new LinearLayout.LayoutParams(dp(40), dp(42)));
        LinearLayout status = new LinearLayout(this);
        status.setOrientation(LinearLayout.HORIZONTAL);
        status.setGravity(Gravity.CENTER_VERTICAL);
        status.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        CvsHudValue stars=new CvsHudValue(this,16);
        status.addView(stars,new LinearLayout.LayoutParams(dp(90),-1));
        CvsWaveArt waveRail=new CvsWaveArt(this,scene.battle.level);
        // Reserve matching width on both sides to centre the wave rail.
        header.addView(new View(this),1,new LinearLayout.LayoutParams(dp(40),1));
        header.addView(waveRail,2,new LinearLayout.LayoutParams(0,dp(42),1));
        CvsHudButton soundSettings=new CvsHudButton(this,CvsHudButton.Icon.MUSIC);
        soundSettings.setContentDescription(text("cvs_audio_settings"));
        soundSettings.setOnClickListener(v -> showAudioSettings());
        header.addView(soundSettings,header.getChildCount()-1,new LinearLayout.LayoutParams(dp(40),dp(42)));
        CvsHudButton remove = new CvsHudButton(this,CvsHudButton.Icon.ERASE);
        remove.setContentDescription(text("cvs_remove"));
        remove.setOnClickListener(v -> {
            scene.setRemoving(!scene.isRemoving());
            remove.setSelected(scene.isRemoving());
        });
        remove.setSelected(false);
        java.util.Arrays.fill(powers,null);
        LinearLayout skills=new LinearLayout(this);
        skills.setGravity(Gravity.CENTER);
        for(int i=0;i<powers.length;i++)if(scene.battle.powers[i].owned()){
            CvsAbilityButton button=new CvsAbilityButton(this,scene.battle,i);
            powers[i]=button;
            button.setOnClickListener(v->{
                if(gameView!=null&&gameView.isRunning()){
                    scene.togglePower(button.index);gameView.invalidate();
                }
            });
            skills.addView(button,new LinearLayout.LayoutParams(0,-1,1));
        }
        status.addView(remove, new LinearLayout.LayoutParams(dp(44), -1));
        {
            layout.addView(header,new LinearLayout.LayoutParams(-1,dp(42)));
            LinearLayout bottom=new LinearLayout(this);
            bottom.setOrientation(LinearLayout.VERTICAL);
            bottom.setPadding(dp(4),0,dp(4),dp(4));
            bottom.setBackgroundColor(0xff192328);
            // Star counter and utility buttons stay directly above the cards.
            View spacer=new View(this);
            status.addView(spacer,1,new LinearLayout.LayoutParams(0,1,1));
            if(skills.getChildCount()>0)bottom.addView(skills,new LinearLayout.LayoutParams(-1,dp(42)));
            bottom.addView(status,new LinearLayout.LayoutParams(-1,dp(36)));
            bottom.addView(deck,new LinearLayout.LayoutParams(-1,dp(64)));
            root.addView(bottom,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
            bottom.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,orr,ob)->{
                scene.setBottomHudHeight(b-t);
                if(gameView!=null)gameView.invalidate();
            });
        }
        final int[] shown = {-1, -1};
        scene.setOnChanged(() -> {
            CvsBattleModel battle = scene.battle;
            if (shown[0] != battle.balance) {
                shown[0] = battle.balance;
                stars.setValue(Integer.toString(battle.balance),CvsHudValue.Icon.STAR,0xffffd477);
                stars.setContentDescription(text("pvs_star_balance")+" "+battle.balance);
            }
            if(++shown[1]%30==0&&audio!=null)audio.score(battle,theme);
            waveRail.update();
            for(CvsAbilityButton abilityButton:powers)if(abilityButton!=null){abilityButton.setSelected(scene.targeting()&&battle.power==abilityButton.index);abilityButton.update(gameView!=null&&gameView.isRunning());}
            deck.updateBattle(battle);
            deck.setActive(scene.activeFighter());
            remove.setSelected(scene.isRemoving());
            if (!battle.running() && !finishedBattle && (battle.loot==null||!battle.loot.flying())) {
                finishedBattle = true;
                refreshRunning();
                showResult(team, battle,story);
            }
        });
        stars.setValue(Integer.toString(scene.battle.balance),CvsHudValue.Icon.STAR,0xffffd477);
        stars.setContentDescription(text("pvs_star_balance")+" "+scene.battle.balance);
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
        beginCountdown(CvsCampaign.CHATS);
        root.requestApplyInsets();
        refreshRunning();
    }

    private void showSaveError(){
        CvsGameDialog.show(this,text("cvs_story_save_error"),"",0,0,0xffe39b91,true,
                getString(android.R.string.ok),null,null,null,null,null);
    }

    private void showAudioSettings() {
        if(isFinishing() || audio==null)return;
        LinearLayout content=new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        LinearLayout mixing=audioSection(content,text("pvs_audio_mixing"));
        addAudioSlider(mixing,"cvs_music_volume",true);
        addAudioSlider(mixing,"cvs_effect_volume",false);
        android.widget.Switch leveling=new android.widget.Switch(this);
        leveling.setText(text("pvs_music_leveling"));
        leveling.setTextColor(0xffdce9e9);
        leveling.setTextSize(14);
        leveling.setPadding(dp(6),dp(4),dp(6),dp(4));
        leveling.setMinHeight(dp(48));
        leveling.setThumbTintList(CvsGameUi.toggleTint(0xffa5e5ce,0xffb0bfc1));
        leveling.setTrackTintList(CvsGameUi.toggleTint(0xff527b6b,0xff425358));
        leveling.setChecked(soundPrefs.getBoolean("music_leveling",true));
        leveling.setOnCheckedChangeListener((v,checked)->{
            soundPrefs.edit().putBoolean("music_leveling",checked).apply();
            if(audio!=null)audio.setMusicLeveling(checked);
        });
        mixing.addView(leveling,new LinearLayout.LayoutParams(-1,-2));
        if(screen!=Screen.BATTLE){
            if(resourceManager==null)resourceManager=new OriGramResourceManager(this,account);
            LinearLayout library=audioSection(content,text("pvs_audio_library"));
            TextView resources=new TextView(this);
            resources.setTextSize(13);resources.setTextColor(0xffaeb9c4);resources.setGravity(Gravity.CENTER);
            resources.setPadding(dp(4),dp(6),dp(4),dp(8));
            resources.setText("@"+OriGramResourceManager.CHANNEL+"\n"+text("pvs_music_download_hint"));
            library.addView(resources,new LinearLayout.LayoutParams(-1,-2));
            Button download=audioAction(library,text("pvs_music_download"),null);
            download.setOnClickListener(v->fetchSongs(null,resources,download));
            audioAction(library,text("pvs_lists"),()->{
                LinearLayout lists=new LinearLayout(this);
                lists.setOrientation(LinearLayout.VERTICAL);
                android.app.Dialog chooser=CvsGameDialog.content(this,text("pvs_lists"),lists);
                if(chooser==null)return;
                for(String list:OriGramMusicCatalog.LISTS){
                    int bytes=0,count=0;
                    for(Song song:OriGramMusicCatalog.ALL)if(song.in(list)){
                        count++;
                        if(OriGramResourceManager.localMusic(this,song)==null)bytes+=song.bytes;
                    }
                    audioAction(lists,text("pvs_list_"+list)+" · "+count+" · "+Math.round(bytes/100000f)/10f+" MB",()->{
                        chooser.dismiss();
                        if(!resourceManager.running())fetchSongs(list,resources,download);
                    });
                }
            });
            audioAction(library,text("pvs_local"),this::localSongs);
        }
        LinearLayout tools=audioSection(content,text("pvs_audio_diagnostics"));
        TextView diagnostic=new TextView(this);
        diagnostic.setTextSize(12);diagnostic.setTextColor(0xffc1cece);diagnostic.setTextIsSelectable(true);
        diagnostic.setPadding(dp(8),dp(8),dp(8),dp(8));
        diagnostic.setBackground(CvsGameUi.shape(this,0xff141e24,0xff334047,10));
        tools.addView(diagnostic,new LinearLayout.LayoutParams(-1,-2));
        Runnable refreshNow=()->{if(audio!=null){String value=audio.musicDiagnostics();
            if(!value.contentEquals(diagnostic.getText()))diagnostic.setText(value);}};
        audioAction(tools,text("pvs_music_retry"),()->{if(audio!=null){audio.retryMusic();refreshNow.run();}});
        audioAction(tools,text("pvs_sfx_test"),()->{if(audio!=null){audio.previewEffects();refreshNow.run();}});
        audioAction(tools,text("pvs_sfx_retry"),()->{if(audio!=null){audio.retryEffects();refreshNow.run();}});
        audioAction(content,text("cvs_audio_credits"),this::showAudioCredits);
        android.app.Dialog dialog=CvsGameDialog.content(this,text("cvs_audio_settings"),content);
        if(dialog==null)return;
        android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
        Runnable refresh=new Runnable(){
            @Override public void run(){
                if(!dialog.isShowing()||audio==null)return;
                refreshNow.run();handler.postDelayed(this,700);
            }
        };
        dialog.setOnDismissListener(d->{
            handler.removeCallbacks(refresh);
            if(resourceManager!=null)resourceManager.cancel();
        });
        refresh.run();
    }

    private void fetchSongs(String list,TextView statusView,Button download){
        if(resourceManager.running()){resourceManager.cancel();return;}
        resourceManager.start(list,(status,working)->{
            statusView.setText(status);
            download.setText(text(working?"pvs_music_cancel":"pvs_music_download"));
            if(!working&&audio!=null)audio.retryMusic();
        });
    }

    private void localSongs(){
        if(resourceManager.running())return;
        LinearLayout songs=new LinearLayout(this);
        songs.setOrientation(LinearLayout.VERTICAL);
        for(Song song:OriGramMusicCatalog.ALL){
            if(OriGramResourceManager.localMusic(this,song)==null)continue;
            Button row=audioAction(songs,song.title,null);
            row.setSingleLine(false);
            row.setOnClickListener(v->CvsGameDialog.show(this,song.title,"Ondrosik · CC0 1.0",0,0,0xff80cbb2,true,
                    text("pvs_preview"),()->{if(audio!=null)audio.preview(song);},
                    text("pvs_delete"),()->{
                        if(resourceManager.remove(song)){
                            songs.removeView(row);
                            if(audio!=null)audio.retryMusic();
                        }
                    },getString(android.R.string.cancel),null));
        }
        if(songs.getChildCount()==0)audioAction(songs,text("pvs_music_download_hint"),null).setEnabled(false);
        android.app.Dialog dialog=CvsGameDialog.content(this,text("pvs_local"),songs);
        if(dialog!=null)dialog.setOnDismissListener(d->{if(audio!=null)audio.preview(null);});
    }

    private LinearLayout audioSection(LinearLayout parent,String name){
        LinearLayout section=new LinearLayout(this);section.setOrientation(LinearLayout.VERTICAL);
        section.setPadding(dp(10),dp(10),dp(10),dp(10));
        section.setBackground(CvsGameUi.shape(this,0xff222d32,0xff3c5156,14));
        TextView title=new TextView(this);title.setText(name);title.setTextSize(14);
        title.setGravity(Gravity.CENTER);title.setTextColor(0xffaeb9c4);
        title.setPadding(0,0,0,dp(8));section.addView(title,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(8);
        parent.addView(section,lp);return section;
    }

    private Button audioAction(LinearLayout parent,String title,Runnable run){
        Button b=new Button(this);CvsHudButton.styleText(b);b.setText(title);b.setTextSize(14);
        b.setMinHeight(dp(44));b.setMinimumHeight(dp(44));
        if(run!=null)b.setOnClickListener(v->run.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(6);
        parent.addView(b,lp);return b;
    }

    private void addAudioSlider(LinearLayout content,String key,boolean music) {
        TextView title=new TextView(this);
        title.setGravity(Gravity.CENTER);title.setTextColor(0xffdce9e9);title.setTextSize(14);
        int value=music?musicVolume:effectsVolume;
        title.setText(text(key)+" · "+value+"%");
        content.addView(title,new LinearLayout.LayoutParams(-1,-2));
        SeekBar slider=new SeekBar(this);
        slider.setMax(100);slider.setProgress(value);
        slider.setProgressTintList(android.content.res.ColorStateList.valueOf(0xff80cbb2));
        slider.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff405358));
        slider.setThumbTintList(android.content.res.ColorStateList.valueOf(0xffa5e5ce));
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
        credits.append(OriGramResourceManager.credits(this));
        String value=credits.toString();
        CvsGameDialog.show(this,text("cvs_audio_credits"),value,0,0,0xff80cbb2,true,
                getString(android.R.string.ok),null,getString(android.R.string.copy),()->{
                    android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                    if(clipboard!=null)clipboard.setPrimaryClip(android.content.ClipData.newPlainText("PvS audio credits",value));
                },null,null);
    }

    private void showResult(CvsRoster.Fighter[] team, CvsBattleModel battle,CvsStoryLevel story) {
        if (isFinishing()) return;
        boolean won = battle.level.result == CvsLevel.Result.WON;
        String message=mode==1?text("pvs_rounds")+" "+battle.level.rounds+" · "+text("pvs_kills")+" "+battle.kills:"";
        if(!storyProgress.settle(activeLoot))message=text("cvs_story_save_error");
        else if(won && story!=null) {
            CvsCampaignProgress before=storyProgress.load(CvsCampaign.CHATS);
            boolean saved=storyProgress.win(story);
            if(!saved)message=text("cvs_story_save_error");
            else if(before!=null && before.completed<story.number) {
                CvsCampaignProgress after=storyProgress.load(CvsCampaign.CHATS);
                if(after!=null) {
                    message+=text("pvs_batteries")+"  +"+(after.balance-before.balance);
                    if(!story.rewardClass.isEmpty())message+="\n"+text("cvs_story_unlocked")+": "+text("cvs_class_"+story.rewardClass.toLowerCase(java.util.Locale.ROOT));
                    String line=CvsGuideScript.victory(story);
                    if(line!=null)message+="\n\n"+text("cvs_guide_pasha")+": "+text(line);
                }
            }
        }
        showResultScreen(won,CvsCampaign.CHATS,battle.breachKind,message,
                won&&story!=null?text("cvs_story_levels"):text("cvs_retry"),
                won&&story!=null?this::returnFromBattle:()->startBattle(team,story),
                won&&story!=null?text("cvs_retry"):text(story==null?"cvs_menu_back":"cvs_story_levels"),
                won&&story!=null?()->startBattle(team,story):this::returnFromBattle);
    }

    private void showResultScreen(boolean won,CvsCampaign side,CvsBattleModel.EnemyKind breach,String message,
                                  String primary,Runnable first,String secondary,Runnable second){
        resultView=new CvsResultView(this,won,side,breach,message,primary,first,secondary,second,
                ()->{if(audio!=null)audio.play(CvsSoundCue.DEFEAT);});
        root.addView(resultView,new FrameLayout.LayoutParams(-1,-1));
        refreshRunning();
    }

    private void beginCountdown(CvsCampaign side){
        countdown=new CvsCountdownView(this,side,go->{if(audio!=null)audio.play(go?CvsSoundCue.BATTLE_START:CvsSoundCue.COUNTDOWN);},()->{
            CvsCountdownView done=countdown;
            if(done==null||!done.isAttachedToWindow()||screen!=Screen.BATTLE||isFinishing())return;
            countdown=null;root.removeView(done);refreshRunning();
        });
        root.addView(countdown,new FrameLayout.LayoutParams(-1,-1));
    }

    private void refreshRunning() {
        boolean foreground=resumed && hasWindowFocus() && !manuallyPaused && !finishedBattle && !isFinishing();
        boolean running=foreground&&countdown==null;
        if(countdown!=null)countdown.setRunning(foreground);
        if(gameView!=null)gameView.setRunning(running);
        for(CvsAbilityButton abilityButton:powers)if(abilityButton!=null)abilityButton.update(running);
        if(audio!=null){
            boolean result=resultView!=null&&finishedBattle&&loading==null;
            audio.setResultMode(result);
            audio.setEffectsAllowed(foreground||(result&&resumed&&hasWindowFocus()&&!isFinishing()));
            // A settings/briefing dialog steals window focus but not the foreground Activity.
            audio.setRunning(resumed && !isFinishing() && !manuallyPaused && (!finishedBattle||result));
        }
        if(pauseButton!=null) {
            pauseButton.setIcon(manuallyPaused ? CvsHudButton.Icon.PLAY : CvsHudButton.Icon.PAUSE);
            pauseButton.setSelected(manuallyPaused);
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
        if(activeLoot!=null)storyProgress.settle(activeLoot);
        resumed = false;
        if(resourceManager!=null)resourceManager.cancel();
        refreshRunning();
        super.onPause();
    }

    @Override protected void onStop() {
        // In the ordinary unlocked case keep the live scene in RAM. onPause
        // has already stopped frames and audio; resume revalidates the account.
        // A configured app passcode still requires returning through LaunchActivity.
        if (!android.text.TextUtils.isEmpty(SharedConfig.passcodeHash) || !validAccount()) finish();
        super.onStop();
    }

    @Override protected void onDestroy() {
        if(android.os.Build.VERSION.SDK_INT>=33&&backCallback!=null){
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback((android.window.OnBackInvokedCallback)backCallback);
            backCallback=null;
        }
        cancelPreparation();
        if(observing){
            NotificationCenter.getInstance(account).removeObserver(accountListener,NotificationCenter.appDidLogout);
            NotificationCenter.getGlobalInstance().removeObserver(accountListener,NotificationCenter.activeAccountChanged);
            observing=false;
        }
        if (gameView != null) gameView.setRunning(false);
        if(resourceManager!=null){resourceManager.cancel();resourceManager=null;}
        if(audio!=null) { audio.close(); audio=null; }
        super.onDestroy();
    }
}
