package org.telegram.ui.minigames;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import java.io.File;
import org.telegram.messenger.OriGramPvSPacks;

/** One optional streamed environmental track, with no independent audio focus.
 * A shared base and at most one chapter texture use independent instances.
 * No PCM bank, no frame callbacks or work when paused. */
@UnstableApi
final class CvsAmbience {
    private static final String BASE_PATH="ambient/computer_hum_loop.ogg";
    private String path;
    private float bus;
    private static final int FADE_MS=220;
    private final Context app;
    private final Handler main=new Handler(Looper.getMainLooper());
    private ExoPlayer player;
    private boolean closed,scene,allowed,attempted;
    private float volume=CvsAudioBalance.DEFAULT_AMBIENCE/100f;
    private long started;
    private String error="";
    private final Runnable tick=new Runnable(){
        @Override public void run(){
            if(closed||player==null||!player.isPlaying())return;
            try{
                long position=player.getCurrentPosition(),duration=player.getDuration();
                long elapsed=SystemClock.elapsedRealtime()-started;
                float gain=envelope(position,duration,elapsed);
                player.setVolume(volume*bus*gain);
                long next=1000;
                if(elapsed<FADE_MS||position<FADE_MS)next=25;
                else if(duration>0){
                    long toFade=duration-position-FADE_MS;
                    next=toFade<=0?25:Math.min(1000,toFade);
                }
                main.postDelayed(this,next);
            }catch(RuntimeException e){fail(e.getClass().getSimpleName());}
        }
    };
    CvsAmbience(Context context){this(context,BASE_PATH,CvsAudioBalance.AMBIENCE_BUS);}
    CvsAmbience(Context context,String path,float bus){
        app=context.getApplicationContext();this.path=path;this.bus=bus;
    }
    void setSource(String value,float gain){
        if(closed)return;
        if(java.util.Objects.equals(path,value)&&bus==gain)return;
        dispose();
        path=value;bus=gain;attempted=false;error="";
        sync();
    }
    void retry(){
        if(closed||player!=null)return;
        attempted=false;error="";sync();
    }
    static float envelope(long position,long duration,long sinceStart){
        float gain=Math.max(0,Math.min(1,sinceStart/(float)FADE_MS));
        gain=Math.min(gain,Math.max(0,Math.min(1,position/(float)FADE_MS)));
        if(duration>0)gain=Math.min(gain,Math.max(0,Math.min(1,(duration-position)/(float)FADE_MS)));
        // Smoothstep, including a zero-gain boundary at the loop seam.
        return gain*gain*(3-2*gain);
    }
    void setScene(boolean value){
        if(closed||scene==value)return;
        scene=value;attempted=false;error="";
        if(!scene)dispose();
        else sync();
    }
    void setAllowed(boolean value){
        if(closed||allowed==value)return;
        allowed=value;sync();
    }
    void setVolume(float value){
        volume=CvsSkeleton.clamp01(value);
        sync();
    }
    private void sync(){
        if(closed)return;
        boolean play=scene&&allowed&&volume>0&&path!=null&&bus>0;
        if(!play){
            main.removeCallbacks(tick);
            if(player!=null)try{
                player.setVolume(0);
                player.setPlayWhenReady(false);
            }catch(RuntimeException e){fail(e.getClass().getSimpleName());}
            return;
        }
        if(player==null){
            if(!attempted)open();
            return;
        }
        try{
            if(!player.getPlayWhenReady())player.setPlayWhenReady(true);
            if(player.isPlaying()){main.removeCallbacks(tick);tick.run();}
        }catch(RuntimeException e){fail(e.getClass().getSimpleName());}
    }
    private void open(){
        attempted=true;
        File file=OriGramPvSPacks.file(app,OriGramPvSPacks.Pack.EFFECTS,path);
        if(file==null){error="NO_PACK";return;}
        try{
            final ExoPlayer candidate=new ExoPlayer.Builder(app).build();
            player=candidate;
            candidate.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_GAME)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),false);
            candidate.setRepeatMode(Player.REPEAT_MODE_ONE);
            candidate.setVolume(0);
            candidate.addListener(new Player.Listener(){
                @Override public void onIsPlayingChanged(boolean playing){
                    if(closed||player!=candidate)return;
                    main.removeCallbacks(tick);
                    if(playing){
                        started=SystemClock.elapsedRealtime();
                        candidate.setVolume(0);
                        main.post(tick);
                    }
                }
                @Override public void onPlayerError(PlaybackException e){
                    if(!closed&&player==candidate)main.post(()->{
                        if(!closed&&player==candidate)fail(e.getErrorCodeName());
                    });
                }
            });
            candidate.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)));
            candidate.setPlayWhenReady(scene&&allowed&&volume>0);
            candidate.prepare();
        }catch(RuntimeException e){fail(e.getClass().getSimpleName());}
    }
    private void fail(String message){
        error=message;dispose();
    }
    String diagnostics(){
        String state=path==null?"OFF":error.isEmpty()?"IDLE":error;
        if(player!=null)state=player.isPlaying()?"PLAYING":player.getPlaybackState()==Player.STATE_BUFFERING?"BUFFERING":"PAUSED";
        return "Ambience "+Math.round(volume*100)+"% · "+state
                +(path==null?"":" · "+path.substring(path.lastIndexOf('/')+1));
    }
    private void dispose(){
        main.removeCallbacks(tick);
        ExoPlayer old=player;player=null;
        if(old!=null)try{old.release();}catch(RuntimeException ignored){}
    }
    void close(){closed=true;dispose();}
}
