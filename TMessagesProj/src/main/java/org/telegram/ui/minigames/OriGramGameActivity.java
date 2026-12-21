package org.telegram.ui.minigames;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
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
import org.telegram.messenger.OriGramPvSPacks;
import org.telegram.messenger.OriGramPvSPacks.Pack;

/** Local host for the rebuilt FvS game; no chat roster or legacy campaign routes. */
public final class OriGramGameActivity extends Activity {
    private OriGramGameView gameView;
    private CvsAudio audio;
    private FvsWalletStore wallets;
    private OriGramResourceManager resourceManager;
    private SharedPreferences soundPrefs;
    private int effectsVolume,musicVolume;
    private boolean resumed;
    private CvsLoading loading;
    private int preparation;
    private Runnable preparationCheck;
    private View coveredScreen;
    private boolean destroyed;
    private android.animation.ValueAnimator portalAnimator;
    private View portalScene,portalCover;
    private void pausePreparationCheck(){
        if(loading!=null&&preparationCheck!=null)loading.removeCallbacks(preparationCheck);
    }
    private void resumePreparationCheck(){
        if(loading!=null&&preparationCheck!=null&&resumed&&!destroyed){
            pausePreparationCheck();loading.post(preparationCheck);
        }
    }
    private void cancelPreparation(){
        preparation++;
        pausePreparationCheck();preparationCheck=null;
        if(loading!=null){
            root.removeView(loading);loading=null;
            if(coveredScreen!=null){coveredScreen.setVisibility(View.VISIBLE);coveredScreen=null;}
            if(resourceManager!=null)resourceManager.cancel();
            if(!destroyed)refreshRunning();
        }
    }

    private void prepareBattle(CvsCampaign side,Runnable start){
        if(loading!=null||isFinishing()||audio==null)return;
        if(!validAccount()){finish();return;}
        int ticket=++preparation;
        coveredScreen=root.getChildCount()==0?null:root.getChildAt(root.getChildCount()-1);
        if(coveredScreen!=null){coveredScreen.animate().cancel();coveredScreen.setAlpha(1);coveredScreen.setTranslationY(0);coveredScreen.setVisibility(View.INVISIBLE);}
        if(audio!=null)audio.stopGuide();
        loading=new CvsLoading(this,side);
        root.addView(loading,new FrameLayout.LayoutParams(-1,-1));
        refreshRunning();
        java.util.EnumSet<CvsSoundCue> cues=FvsSoundPreload.effects();
        audio.ready(cues);
        if(resourceManager==null)resourceManager=new OriGramResourceManager(this,account);
        long now=android.os.SystemClock.elapsedRealtime();
        class Pending implements Runnable {
            boolean musicReady;
            void scan(){
                org.telegram.messenger.Utilities.globalQueue.postRunnable(()->{
                    java.util.Set<Song> local=new java.util.LinkedHashSet<>();
                    for(Song song:OriGramMusicCatalog.ALL)
                        if(OriGramResourceManager.localMusic(getApplicationContext(),song)!=null)local.add(song);
                    runOnUiThread(()->{
                        if(ticket!=preparation||destroyed||isFinishing()||audio==null||musicReady)return;
                        audio.installed(local);musicReady=true;
                    });
                });
            }
            public void run(){
                if(ticket!=preparation||loading==null||audio==null||destroyed||isFinishing()||!resumed)return;
                if(!validAccount()){cancelPreparation();finish();return;}
                long elapsed=android.os.SystemClock.elapsedRealtime()-now;
                if(resumed&&(musicReady||elapsed>4000)&&(audio.ready(cues)||elapsed>4000)){
                    cancelPreparation();start.run();
                }else loading.postDelayed(this,80);
            }
        }
        Pending pending=new Pending();
        pending.musicReady=musicVolume==0;
        if(!pending.musicReady)pending.scan();
        preparationCheck=pending;
        resumePreparationCheck();
    }
    private boolean manuallyPaused;
    private boolean finishedBattle;
    private FvsResultView resultView;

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
    private FrameLayout root;
    private final FvsModeGlow screenGlow=new FvsModeGlow();
    private CvsRoute activeRoute=CvsRoute.FREEDOM_DEFENSE;
    private enum Screen { MENU, ARMY, TRIAL, PILOT_ROSTER, PILOT }
    private Screen screen=Screen.MENU;
    private FvsWorldCamera.Zone homeZone=FvsWorldCamera.Zone.CENTER;

    public static void open(Activity activity, int account) {
        if (!FvsAccount.valid(account)) return;
        Intent intent = new Intent(activity, OriGramGameActivity.class);
        intent.putExtra("account", account);
        activity.startActivity(intent);
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private static String text(String key) {
        return OriGramSettingsStrings.ogText(key);
    }

    /** Immersive mode is confined to this Activity; system gestures remain available. */
    private void enterImmersiveMode(){
        android.view.Window window=getWindow();
        if(android.os.Build.VERSION.SDK_INT>=28){
            android.view.WindowManager.LayoutParams params=window.getAttributes();
            params.layoutInDisplayCutoutMode=android.os.Build.VERSION.SDK_INT>=30?android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS:android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(params);
        }
        window.setNavigationBarColor(android.graphics.Color.TRANSPARENT);
        if(android.os.Build.VERSION.SDK_INT>=29)window.setNavigationBarContrastEnforced(false);
        if(android.os.Build.VERSION.SDK_INT>=30){
            window.setDecorFitsSystemWindows(false);
            android.view.WindowInsetsController controller=window.getInsetsController();
            if(controller!=null){
                controller.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(android.view.WindowInsets.Type.systemBars());
            }
        }else{
            window.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_FULLSCREEN|
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        account = getIntent().getIntExtra("account", -1);
        if (account < 0 || !FvsAccount.valid(account)) {
            finish();
            return;
        }
        NotificationCenter.getInstance(account).addObserver(accountListener,NotificationCenter.appDidLogout);
        NotificationCenter.getGlobalInstance().addObserver(accountListener,NotificationCenter.activeAccountChanged);
        observing=true;
        manuallyPaused = false;
        root = new FrameLayout(this);
        root.setClipToPadding(false);
        root.setForegroundGravity(android.view.Gravity.FILL);
        root.setForeground(screenGlow);
        root.setBackgroundColor(0xff14191e);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            // Transient system bars overlay the scene, without shrinking or moving it.
            // Keep hardware cutouts safe, including after landscape rotation.
            int left=0,top=0,right=0,bottom=0;
            if(android.os.Build.VERSION.SDK_INT>=28){
                android.view.DisplayCutout cutout=insets.getDisplayCutout();
                if(cutout!=null){
                    left=cutout.getSafeInsetLeft();top=cutout.getSafeInsetTop();
                    right=cutout.getSafeInsetRight();bottom=cutout.getSafeInsetBottom();
                }
            }
            if(view.getPaddingLeft()!=left||view.getPaddingTop()!=top||
                    view.getPaddingRight()!=right||view.getPaddingBottom()!=bottom){
                view.setPadding(left,top,right,bottom);
            }
            for(int i=0;i<root.getChildCount();i++){
                View child=root.getChildAt(i);
                if(child instanceof FvsSpatialHomeView){
                    FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)child.getLayoutParams();
                    if(lp.leftMargin!=-left||lp.topMargin!=-top||lp.rightMargin!=-right||lp.bottomMargin!=-bottom){
                        lp.setMargins(-left,-top,-right,-bottom);child.setLayoutParams(lp);
                    }
                    int safeL=left,safeT=top,safeR=right,safeB=bottom;
                    if(android.os.Build.VERSION.SDK_INT>=30){
                        android.graphics.Insets nav=insets.getInsetsIgnoringVisibility(android.view.WindowInsets.Type.navigationBars());
                        safeL=Math.max(safeL,nav.left);safeT=Math.max(safeT,nav.top);
                        safeR=Math.max(safeR,nav.right);safeB=Math.max(safeB,nav.bottom);
                    }
                    ((FvsSpatialHomeView)child).setSafeInsets(safeL,safeT,safeR,safeB);
                }
            }
            if(android.os.Build.VERSION.SDK_INT>=30)return android.view.WindowInsets.CONSUMED;
            return insets.consumeSystemWindowInsets();
        });
        wallets=new FvsWalletStore(this,account);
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
        enterImmersiveMode();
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
        return FvsAccount.valid(account);
    }

    private void clearScreen(Screen next) {
        cancelPortal(false);
        cancelPreparation();
        if(gameView!=null)gameView.setRunning(false);
        if(audio!=null){audio.stopGuide();audio.setBattleScene(false);}
        gameView=null;resultView=null;
        screenGlow.setTint(0);
        for(int i=0;i<root.getChildCount();i++)root.getChildAt(i).animate().cancel();
        root.removeAllViews();
        manuallyPaused=false;finishedBattle=false;
        screen=next;
        if(audio!=null)audio.selectMusic(next==Screen.PILOT||next==Screen.TRIAL?CvsMusic.Track.BATTLE:CvsMusic.Track.MENU);
    }

    /** Restore every transformed property on cancellation; no stale callbacks may change screens. */
    private boolean cancelPortal(boolean restoreHome){
        if(portalAnimator==null&&portalCover==null)return false;
        android.animation.ValueAnimator a=portalAnimator;portalAnimator=null;
        if(a!=null){a.removeAllListeners();a.removeAllUpdateListeners();a.cancel();}
        View child=portalScene,cover=portalCover;
        portalScene=null;portalCover=null;
        if(child!=null){
            child.setScaleX(1);child.setScaleY(1);child.setTranslationX(0);child.setTranslationY(0);
            child.setPivotX(child.getWidth()*.5f);child.setPivotY(child.getHeight()*.5f);
            child.setAlpha(1);
        }
        if(cover!=null&&root!=null)root.removeView(cover);
        if(restoreHome&&child instanceof FvsSpatialHomeView)((FvsSpatialHomeView)child).restoreAfterPortal();
        return true;
    }

    /** Zoom toward a world object, or reveal the next screen. The shield consumes taps only. */
    private boolean animatePortal(View child,float x,float y,float zoom,boolean outgoing,Runnable complete){
        if(child==null||root==null||child.getParent()!=root||!resumed||!hasWindowFocus()||
                destroyed||isFinishing()||portalAnimator!=null)return false;
        child.animate().cancel();child.setAlpha(1);child.setTranslationY(0);
        if(child instanceof FvsSpatialHomeView)((FvsSpatialHomeView)child).freezeForPortal();
        View cover=new View(this);cover.setBackgroundColor(0xff171b1c);cover.setClickable(true);
        cover.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(cover,new FrameLayout.LayoutParams(-1,-1));
        portalScene=child;portalCover=cover;
        android.animation.ValueAnimator animator=android.animation.ValueAnimator.ofFloat(0f,1f);
        portalAnimator=animator;
        java.util.function.Consumer<Float> apply=progress->{
            float f=outgoing?progress:1-progress;
            int w=child.getWidth(),h=child.getHeight();
            child.setPivotX(w*x);child.setPivotY(h*y);
            float scale=FvsPortalGeometry.scale(zoom,f);
            child.setScaleX(scale);child.setScaleY(scale);
            child.setTranslationX(FvsPortalGeometry.translation(w,x,f));
            child.setTranslationY(FvsPortalGeometry.translation(h,y,f));
            cover.setAlpha(FvsPortalGeometry.cover(f));
        };
        apply.accept(0f);
        animator.setDuration(outgoing?340:270);
        animator.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        animator.addUpdateListener(v->apply.accept((Float)v.getAnimatedValue()));
        animator.addListener(new android.animation.AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(android.animation.Animator animation){
                if(portalAnimator!=animator)return;
                cancelPortal(!outgoing);
                if(destroyed||isFinishing()||!resumed||!hasWindowFocus()){
                    refreshRunning();return;
                }
                if(complete!=null)complete.run();
                refreshRunning();
            }
        });
        refreshRunning();animator.start();return true;
    }
    private void revealPortal(float x,float y,float zoom){
        View child=root.getChildCount()==1?root.getChildAt(0):null;
        if(!animatePortal(child,x,y,zoom,false,null))enterScreen();
    }
    private void enterScreen(){
        if(root.getChildCount()!=1)return;
        View child=root.getChildAt(0);child.animate().cancel();child.setAlpha(.88f);child.setTranslationY(dp(3));
        child.animate().alpha(1).translationY(0).setDuration(180).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }
    private void showMenu() {
        if(!validAccount()){finish();return;}
        boolean returning=screen==Screen.PILOT_ROSTER&&homeZone==FvsPortalGeometry.routeZone(activeRoute);
        clearScreen(Screen.MENU);
        root.addView(new FvsSpatialHomeView(this,this::finish,this::showAudioSettings,this::showTrial,this::selectRoute,audio,wallets.balance(FvsCurrency.KEYS),wallets.balance(FvsCurrency.EYES),wallets.wins(),wallets.losses(),homeZone,zone->homeZone=zone,wallets),new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();
        if(returning)revealPortal(FvsPortalGeometry.routeX(activeRoute),FvsPortalGeometry.routeY(),2.15f);
        else enterScreen();
        refreshRunning();
    }

    private void showArmy(){
        homeZone=FvsWorldCamera.Zone.ALMANAC;
        showMenu();
    }

    private void showTrial(){
        if(!validAccount()){finish();return;}
        if(audio==null){startTrial();return;}
        prepareBattle(activeRoute.mode,this::startTrial);
    }
    private void startTrial(){
        if(!validAccount()){finish();return;}
        clearScreen(Screen.TRIAL);
        FvsTrialView view=new FvsTrialView(this,this::showArmy,()->{manuallyPaused=!manuallyPaused;refreshRunning();},audio,screenGlow);
        gameView=view.game;root.addView(view,new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();revealPortal(.5f,.5f,1.13f);refreshRunning();
    }

    private void showPilot(){
        if(!validAccount()){finish();return;}
        boolean entering=screen==Screen.MENU;
        clearScreen(Screen.PILOT_ROSTER);
        root.addView(new FvsLoadoutView(this,activeRoute,this::showMenu,this::preparePilot),new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();
        if(entering)revealPortal(.5f,.5f,1.06f);else enterScreen();
        refreshRunning();
    }
    private void preparePilot(FvsUnit[] chosen){
        if(!validAccount()){finish();return;}
        FvsUnit[] deck=FvsCampaignBattle.validateDeck(FvsUnit.faction(activeRoute),chosen);
        if(audio==null){startPilot(deck);return;}
        prepareBattle(activeRoute.mode,()->startPilot(deck));
    }
    private void startPilot(FvsUnit[] chosen){
        if(!validAccount()){finish();return;}
        clearScreen(Screen.PILOT);
        FvsCampaignView view=new FvsCampaignView(this,activeRoute,this::showPilot,()->preparePilot(chosen),()->{manuallyPaused=!manuallyPaused;refreshRunning();},audio,chosen,won->finishPilot(won,chosen),screenGlow);
        gameView=view.game;root.addView(view,new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();revealPortal(.5f,.5f,1.13f);refreshRunning();
    }

    private void finishPilot(boolean won,FvsUnit[] chosen){
        if(finishedBattle||screen!=Screen.PILOT||isFinishing())return;
        finishedBattle=true;
        View child=root.getChildAt(0);
        FvsCampaignBattle battle=child instanceof FvsCampaignView?((FvsCampaignView)child).battleState():null;
        int wave=battle==null?1:battle.wave;
        int score=battle==null?0:battle.role==FvsUnit.Role.DEFENSE?battle.trial.defeated:battle.trial.breaches;
        int reward=battle==null?0:wallets.recordResult(FvsCurrency.of(battle.faction),battle.loot.earned(),won);
        resultView=new FvsResultView(this,activeRoute,won,wave,score,reward,()->preparePilot(chosen),this::showPilot,audio);
        child.setVisibility(View.INVISIBLE);
        root.addView(resultView,new FrameLayout.LayoutParams(-1,-1));refreshRunning();
    }

    private void selectRoute(CvsRoute route) {
        if(!validAccount()){finish();return;}
        if(screen!=Screen.MENU||portalAnimator!=null||loading!=null)return;
        Runnable enter=()->{
            activeRoute=route;homeZone=FvsPortalGeometry.routeZone(route);showPilot();
        };
        View child=root.getChildCount()==1?root.getChildAt(0):null;
        if(child instanceof FvsSpatialHomeView){
            FvsSpatialHomeView hub=(FvsSpatialHomeView)child;
            if(animatePortal(hub,hub.routePortalX(route),hub.routePortalY(route),2.15f,true,enter))return;
        }
        enter.run();
    }

    @Override public void onBackPressed() {
        if(isFinishing()||destroyed||root==null)return;
        if(cancelPortal(true)){refreshRunning();return;}
        if(loading!=null){cancelPreparation();return;}
        if(screen==Screen.TRIAL||screen==Screen.PILOT){
            View child=root.getChildAt(0);
            if(resultView==null){
                if(child instanceof FvsTrialView&&((FvsTrialView)child).dismissPause())return;
                if(child instanceof FvsCampaignView&&((FvsCampaignView)child).dismissPause())return;
                if(gameView!=null&&gameView.cancelDrag()){gameView.invalidate();return;}
            }
            if(screen==Screen.TRIAL)showArmy();else showPilot();
        }else if(screen==Screen.MENU){
            android.view.View child=root.getChildAt(0);
            if(child instanceof FvsSpatialHomeView&&((FvsSpatialHomeView)child).backToCenter())return;
            finish();
        }
        else showMenu();
    }

    private void showAudioSettings() {
        if(isFinishing() || audio==null)return;

        LinearLayout content=new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        LinearLayout mixing=audioSection(content,text("pvs_audio_mixing"));
        addAudioSlider(mixing,"cvs_music_volume","music");
        addAudioSlider(mixing,"cvs_effect_volume","effects");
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
        {
            if(resourceManager==null)resourceManager=new OriGramResourceManager(this,account);
            LinearLayout library=audioSection(content,text("pvs_audio_library"));
            TextView resources=new TextView(this);
            resources.setTextSize(13);resources.setTextColor(0xffaeb9c4);resources.setGravity(Gravity.CENTER);
            resources.setPadding(dp(4),dp(6),dp(4),dp(8));
            resources.setText("@"+OriGramResourceManager.CHANNEL+"\n"+text("pvs_audio_pack_hint"));
            library.addView(resources,new LinearLayout.LayoutParams(-1,-2));
            Button effects=audioAction(library,packLabel(Pack.EFFECTS),null);
            Button music=audioAction(library,packLabel(Pack.MUSIC),null);
            effects.setOnClickListener(v->fetchPack(Pack.EFFECTS,resources,effects,music));
            music.setOnClickListener(v->fetchPack(Pack.MUSIC,resources,music,effects));
            audioAction(library,text("pvs_local"),this::localSongs);
        }
        Button reveal=audioAction(content,text("pvs_audio_diagnostics"),null);
        LinearLayout tools=audioSection(content,text("pvs_audio_diagnostics"));
        tools.setVisibility(View.GONE);
        reveal.setOnClickListener(v->{boolean open=tools.getVisibility()!=View.VISIBLE;tools.setVisibility(open?View.VISIBLE:View.GONE);reveal.setSelected(open);reveal.setText(text(open?"fvs_audio_hide_diagnostics":"pvs_audio_diagnostics"));});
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
        android.app.Dialog dialog=CvsGameDialog.content(this,text("cvs_audio_settings"),content,getString(android.R.string.ok));
        if(dialog==null)return;
        android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
        Runnable refresh=new Runnable(){
            @Override public void run(){
                if(!dialog.isShowing()||audio==null)return;
                if(tools.getVisibility()==View.VISIBLE)refreshNow.run();handler.postDelayed(this,700);
            }
        };
        dialog.setOnDismissListener(d->{
            handler.removeCallbacks(refresh);
            if(resourceManager!=null)resourceManager.cancel();
        });
        refresh.run();
    }

    private String packLabel(Pack pack){
        String name=text(pack==Pack.EFFECTS?"pvs_effects_pack":"pvs_music_pack");
        return name+" · "+(OriGramPvSPacks.installed(this,pack)?text("pvs_pack_installed"):
                Math.round(pack.bytes/1048576f)+" MiB");
    }
    private void fetchPack(Pack pack,TextView statusView,Button download,Button other){
        if(resourceManager.running()){resourceManager.cancel();return;}
        resourceManager.startPack(pack,(status,working)->{
            statusView.setText(status);
            download.setText(working?text("pvs_music_cancel"):packLabel(pack));
            other.setEnabled(!working);
            if(!working&&audio!=null&&OriGramPvSPacks.installed(this,pack)){
                if(pack==Pack.MUSIC)audio.retryMusic();
                else audio.retryEffects();
            }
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
            row.setOnClickListener(v->{
                boolean packed=OriGramResourceManager.packedMusic(this,song);
                CvsGameDialog.show(this,song.title,song.credit+" · "+song.license,0,0,0xff80cbb2,true,
                        text("pvs_preview"),()->{if(audio!=null)audio.preview(song);},
                        packed?null:text("pvs_delete"),packed?null:()->{
                            if(resourceManager.remove(song)){
                                songs.removeView(row);
                                if(audio!=null)audio.retryMusic();
                            }
                        },getString(android.R.string.cancel),null);
            });
        }
        if(songs.getChildCount()==0)audioAction(songs,text("pvs_music_download_hint"),null).setEnabled(false);
        android.app.Dialog dialog=CvsGameDialog.content(this,text("pvs_local"),songs);
        if(dialog!=null)dialog.setOnDismissListener(d->{if(audio!=null)audio.preview(null);});
    }

    private LinearLayout audioSection(LinearLayout parent,String name){
        LinearLayout section=new LinearLayout(this);section.setOrientation(LinearLayout.VERTICAL);
        section.setPadding(dp(10),dp(10),dp(10),dp(10));
        FvsUi.panel(section,FvsUi.FREEDOM);
        TextView title=new TextView(this);title.setText(name);title.setTextSize(14);
        title.setGravity(Gravity.CENTER);title.setTextColor(0xffaeb9c4);
        title.setPadding(0,0,0,dp(8));section.addView(title,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(8);
        parent.addView(section,lp);return section;
    }

    private Button audioAction(LinearLayout parent,String title,Runnable run){
        Button b=new Button(this);FvsUi.action(b,FvsUi.FREEDOM);b.setText(title);b.setTextSize(14);
        b.setMinHeight(dp(44));b.setMinimumHeight(dp(44));
        if(run!=null)b.setOnClickListener(v->run.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(6);
        parent.addView(b,lp);return b;
    }

    private void addAudioSlider(LinearLayout content,String key,String bus) {
        TextView title=new TextView(this);
        title.setGravity(Gravity.CENTER);title.setTextColor(0xffdce9e9);title.setTextSize(14);
        int value="music".equals(bus)?musicVolume:effectsVolume;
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
                if("music".equals(bus)) {
                    musicVolume=progress;
                    if(audio!=null)audio.setMusicVolume(progress/100f);
                } else {
                    effectsVolume=progress;
                    if(audio!=null)audio.setVolume(progress/100f);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {
                soundPrefs.edit().putInt(bus,bar.getProgress()).apply();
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

    private void refreshRunning() {
        boolean foreground=!destroyed&&resumed&&hasWindowFocus()&&!manuallyPaused&&!finishedBattle&&!isFinishing();
        boolean running=foreground&&loading==null&&portalAnimator==null;
        if(gameView!=null)gameView.setRunning(running);
        if(audio!=null){
            boolean result=resultView!=null&&finishedBattle&&loading==null;
            audio.setResultMode(result);
            audio.setBattleScene((screen==Screen.PILOT||screen==Screen.TRIAL)&&!finishedBattle);
            audio.setEffectsAllowed(foreground||(result&&resumed&&hasWindowFocus()&&!isFinishing()));
            audio.setRunning(resumed&&!isFinishing()&&!manuallyPaused&&(!finishedBattle||result));
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (!validAccount()) {
            finish();
            return;
        }
        resumed = true;
        enterImmersiveMode();
        refreshRunning();resumePreparationCheck();
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !validAccount()) {
            finish();
            return;
        }
        if(!hasFocus)cancelPortal(true);
        if(hasFocus&&resumed&&!isFinishing())enterImmersiveMode();
        refreshRunning();
        if(hasFocus && audio!=null)audio.retryFocusIfNeeded();
    }

    @Override protected void onPause() {
        resumed = false;
        cancelPortal(true);
        pausePreparationCheck();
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
        destroyed=true;resumed=false;
        cancelPortal(false);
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
        gameView=null;resultView=null;
        if(root!=null){for(int i=0;i<root.getChildCount();i++)root.getChildAt(i).animate().cancel();root.removeAllViews();root.setForeground(null);}
        if(resourceManager!=null){resourceManager.cancel();resourceManager=null;}
        if(audio!=null) { audio.close(); audio=null; }
        super.onDestroy();
    }
}
