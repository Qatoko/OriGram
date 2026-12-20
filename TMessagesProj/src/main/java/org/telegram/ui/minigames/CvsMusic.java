package org.telegram.ui.minigames;

import android.content.Context;
import org.telegram.messenger.OriGramResourceManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.DefaultAudioSink;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.util.UnstableApi;
import java.util.ArrayList;
import java.util.Collections;
import org.telegram.messenger.OriGramMusicCatalog;
import org.telegram.messenger.OriGramMusicCatalog.Song;

/** Music is read exclusively from the app-private Resource Manager catalogue.
 * A single focus owner (CvsAudio) controls both the music and SoundPool. */
@UnstableApi
final class CvsMusic {
    enum Track {
        MENU("menu"), BATTLE("battle"), MINIGAME("minigame"),
        BOSS("boss"), NIGHT("night"), FOG("fog"), WATER("water"),
        SHOP("shop"), FINALE("finale");
        final String file;
        Track(String file){this.file=file;}
    }
    private static final String TAG="OriGramPvSMusic";
    private Song current,preview;
    private ArrayList<Song> installed;
    private int scan;
    // Keep directory scans out of rendering and adaptive transitions.
    private void refreshLibrary(){
        int ticket=++scan;
        org.telegram.messenger.Utilities.globalQueue.postRunnable(()->{
            ArrayList<Song> files=new ArrayList<>();
            for(Song s:OriGramMusicCatalog.ALL)
                if(OriGramResourceManager.localMusic(app,s)!=null)files.add(s);
            main.post(()->{
                if(closed||ticket!=scan)return;
                installed=files;
                if(preview==null&&desired!=null)load();
            });
        });
    }
    private int energy,playingEnergy,cut=-1;
    private Track playingTrack;
    private float envelope;
    private final Runnable tick=new Runnable(){
        @Override public void run(){
            if(closed||player==null||!player.isPlaying())return;
            long pos=player.getCurrentPosition();
            if(preview==null&&choices.size()>1&&cut<0&&(playingTrack!=desired||playingEnergy!=energy)){
                cut=current.boundary(Math.max(24000,pos+1000));
            }
            if(cut>=0&&pos>=cut){load();return;}
            envelope=Math.min(1,pos/900f);
            if(cut>=0)envelope=Math.min(envelope,(cut-pos)/900f);
            try{player.setVolume(volume*MUSIC_BUS*envelope);}
            catch(RuntimeException e){fail(e.getClass().getSimpleName());return;}
            main.postDelayed(this,envelope<1||cut>=0&&cut-pos<1200?32:200);
        }
    };
    private static final int TIMEOUT_MS=10000;
    private final Context app;
    private final Handler main=new Handler(Looper.getMainLooper());
    private ExoPlayer player;
    private Track desired;
    private boolean closed,allowed;
    private float volume=.40f;
    private static final float MUSIC_BUS=CvsAudioBalance.MUSIC_BUS;
    private boolean leveling=true;
    private CvsMusicProcessor processor;
    private String currentAsset="",lastError="";
    private final ArrayList<Song> choices=new ArrayList<>();
    private int index;
    private final Runnable timeout=()->{
        if(!closed&&player!=null&&player.getPlaybackState()==Player.STATE_BUFFERING){
            fail("Prepare timeout");
        }
    };
    CvsMusic(Context context){app=context.getApplicationContext();refreshLibrary();}
    void select(Track track){
        if(closed||track==null)return;
        if(track==desired&&preview==null)return;
        preview=null;desired=track;energy=0;
        // Explicit scene navigation never waits for a musical phrase or track end.
        load();
    }
    void adapt(Track track,int intensity){
        if(closed||track==null)return;
        if(track!=desired){
            desired=track;energy=intensity;
            if(preview==null)load();
            return;
        }
        if(intensity==energy)return;
        energy=intensity;
        if(playingTrack==desired&&playingEnergy==energy)cut=-1;
    }
    void preview(Song song){
        if(!closed&&song!=preview){preview=song;load();}
    }
    void installed(java.util.Collection<Song> songs){
        if(closed)return;
        scan++;
        installed=new ArrayList<>(songs);
        if(preview==null&&desired!=null&&(player==null||choices.size()<2))load();
    }
    void retry(){if(!closed&&desired!=null){preview=null;refreshLibrary();}}
    private void load(){
        dispose();lastError="";currentAsset="";index=0;cut=-1;envelope=0;
        playingTrack=desired;playingEnergy=energy;
        choices.clear();
        if(preview!=null)choices.add(preview);
        else {
            if(installed!=null&&desired!=null)for(Song song:installed)
                if(song.in(desired.file))choices.add(song);
            Collections.shuffle(choices);
            choices.sort((a,b)->Integer.compare(FvsMusicPolicy.rank(a,desired.file,energy,current),
                    FvsMusicPolicy.rank(b,desired.file,energy,current)));
        }
        if(choices.isEmpty()){current=null;lastError=desired==null?"No scene selected":"No downloaded music for "+desired.file;return;}
        attempt();
    }
    private void attempt(){
        if(closed)return;
        dispose();
        if(index>=choices.size()){
            Log.w(TAG,"All music candidates failed: "+lastError);return;
        }
        Song source=choices.get(index++);
        currentAsset=source.title;
        java.io.File file=OriGramResourceManager.localMusic(app,source);
        if(file==null){fail("Missing");return;}
        current=source;
        envelope=0;
        try{
            final CvsMusicProcessor pcm=new CvsMusicProcessor(leveling);
            DefaultRenderersFactory renderers=new DefaultRenderersFactory(app){
                @Override protected AudioSink buildAudioSink(Context context,boolean enableFloatOutput,boolean enableAudioOutputPlaybackParams){
                    // Force integer PCM through our processor; no device-specific
                    // global equalizer or audio session effects.
                    return new DefaultAudioSink.Builder(context)
                            .setEnableFloatOutput(false)
                            .setAudioProcessors(new AudioProcessor[]{pcm}).build();
                }
            };
            final ExoPlayer candidate=new ExoPlayer.Builder(app,renderers).build();
            processor=pcm;
            player=candidate;
            candidate.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(C.USAGE_GAME).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),false);
            candidate.setRepeatMode(Player.REPEAT_MODE_OFF);
            candidate.setVolume(volume*MUSIC_BUS*envelope);
            candidate.addListener(new Player.Listener(){
                @Override public void onPlaybackStateChanged(int state){
                    if(player!=candidate||closed)return;
                    main.removeCallbacks(timeout);
                    if(state==Player.STATE_BUFFERING)main.postDelayed(timeout,TIMEOUT_MS);
                    if(state==Player.STATE_ENDED){
                        main.post(()->{if(!closed&&player==candidate){preview=null;load();}});
                    }
                    if(state==Player.STATE_READY){
                        lastError="";
                        Log.i(TAG,"Ready "+currentAsset+" duration="+candidate.getDuration());
                    }
                }
                @Override public void onIsPlayingChanged(boolean playing){
                    if(player!=candidate||closed)return;
                    main.removeCallbacks(tick);
                    if(playing)main.post(tick);
                }
                @Override public void onPlayerError(PlaybackException error){
                    if(player==candidate&&!closed)fail(error.getErrorCodeName());
                }
            });
            candidate.setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(file)));
            candidate.setPlayWhenReady(allowed&&volume>0);
            candidate.prepare();
            main.removeCallbacks(timeout);
            main.postDelayed(timeout,TIMEOUT_MS);
        }catch(RuntimeException e){fail(e.getClass().getSimpleName());}
    }
    private void fail(String error){
        lastError=error+" ("+currentAsset+")";
        Log.w(TAG,lastError);
        dispose();
        // Queue fallback to avoid releasing/recreating the player recursively in a listener.
        main.removeCallbacks(next);
        main.post(next);
    }
    private final Runnable next=()->{if(!closed)attempt();};
    private void sync(){
        if(player==null||closed)return;
        try{
            player.setVolume(volume*MUSIC_BUS*envelope);
            player.setPlayWhenReady(allowed&&volume>0);
        }catch(RuntimeException e){fail(e.getClass().getSimpleName());}
    }
    void setLeveling(boolean value){leveling=value;if(processor!=null)processor.setEnabled(value);}
    void setAllowed(boolean value){allowed=value;sync();}
    void setVolume(float value){volume=CvsSkeleton.clamp01(value);sync();}
    String diagnostics(){
        String state="NO_PLAYER";long pos=0,duration=0;
        if(player!=null){
            try{
                state=player.isPlaying()?"PLAYING":player.getPlaybackState()==Player.STATE_READY?"READY"
                        :player.getPlaybackState()==Player.STATE_BUFFERING?"BUFFERING"
                        :player.getPlaybackState()==Player.STATE_ENDED?"ENDED":"IDLE";
                pos=player.getCurrentPosition();duration=player.getDuration();
            }catch(RuntimeException e){state=e.getClass().getSimpleName();}
        }
        String asset=currentAsset.isEmpty()?"—":currentAsset;
        return "Media3 · "+(desired==null?"—":desired.name())+" / "+asset
                +"\n"+state+" · "+pos+" / "+Math.max(0,duration)+" ms"
                +"\nMusic "+Math.round(volume*100)+"% · bus="+Math.round(volume*MUSIC_BUS*1000)/10f+"% · allowed="+allowed
                +"\nDynamics "+(leveling?(processor!=null&&processor.isProcessing()?"ACTIVE":"WAITING"):"OFF")
                +(lastError.isEmpty()?"":"\n"+lastError);
    }
    private void dispose(){
        main.removeCallbacks(tick);main.removeCallbacks(timeout);main.removeCallbacks(next);
        ExoPlayer old=player;player=null;processor=null;
        if(old!=null)try{old.release();}catch(RuntimeException ignored){}
    }
    void close(){if(!closed){closed=true;allowed=false;dispose();}}
}
