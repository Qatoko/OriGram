package org.telegram.ui.minigames;

import android.content.Context;
import org.telegram.messenger.R;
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
import java.io.IOException;
import java.util.ArrayList;

/** Required tracks are compiled Android raw resources, not discovered via AssetManager.list().
 * A single focus owner (CvsAudio) controls both the music and SoundPool. */
@UnstableApi
final class CvsMusic {
    enum Track {
        MENU("menu"), BATTLE("battle"), BATTLE_ALT("battle_alt"),
        BOSS("boss"), NIGHT("night"), FOG("fog"), WATER("water"),
        SHOP("shop"), FINALE("finale");
        final String file;
        Track(String file){this.file=file;}
    }
    private static final String TAG="OriGramPvSMusic";
    private static int resource(Track track){
        switch(track){
            case MENU:return R.raw.pvs_music_menu;
            case BATTLE:return R.raw.pvs_music_battle;
            case FINALE:return R.raw.pvs_music_finale;
            default:return 0;
        }
    }
    private static final class Source {
        final String name,uri;
        Source(String name,String uri){this.name=name;this.uri=uri;}
    }
    private static final int TIMEOUT_MS=10000;
    private final Context app;
    private final Handler main=new Handler(Looper.getMainLooper());
    private ExoPlayer player;
    private Track desired;
    private boolean closed,allowed;
    private float volume=.42f;
    private static final float MUSIC_BUS=.72f;
    private boolean leveling=true;
    private CvsMusicProcessor processor;
    private String currentAsset="",lastError="";
    private Source[] choices=new Source[0];
    private int index;
    private final Runnable timeout=()->{
        if(!closed&&player!=null&&player.getPlaybackState()==Player.STATE_BUFFERING){
            fail("Prepare timeout");
        }
    };
    CvsMusic(Context context){app=context.getApplicationContext();}
    void select(Track track){
        if(closed||track==null||track==desired)return;
        desired=track;
        load();
    }
    void retry(){if(!closed&&desired!=null)load();}
    private void load(){
        dispose();lastError="";currentAsset="";index=0;
        Track[] tracks=desired==Track.BOSS?new Track[]{Track.BOSS,Track.FINALE,Track.BATTLE}
                :desired==Track.MENU?new Track[]{Track.MENU,Track.BATTLE}
                :desired==Track.BATTLE?new Track[]{Track.BATTLE,Track.MENU}
                :new Track[]{desired,Track.BATTLE,Track.MENU};
        ArrayList<Source> available=new ArrayList<>();
        for(Track t:tracks){
            java.io.File cached=OriGramResourceManager.localMusic(app,t.file);
            if(cached!=null)available.add(new Source(t.file+" (Telegram)",android.net.Uri.fromFile(cached).toString()));
            int id=resource(t);
            if(id!=0){
                // Compiled IDs ensure the build fails if any required track is absent.
                // Direct resource URI avoids listing APK assets entirely.
                available.add(new Source(t.file+".ogg","android.resource://"+app.getPackageName()+"/"+id));
            }else{
                // Optional future tracks can still be supplied as local assets.
                for(String ext:new String[]{".ogg",".mp3"}){
                    String name="origram/cvs/music/"+t.file+ext;
                    try(java.io.InputStream in=app.getAssets().open(name)){
                        available.add(new Source(t.file+ext,"asset:///"+name));
                    }catch(IOException|RuntimeException ignored){}
                }
            }
        }
        choices=available.toArray(new Source[0]);
        if(choices.length==0){lastError="No packaged music resources ("+desired+")";Log.w(TAG,lastError);return;}
        attempt();
    }
    private void attempt(){
        if(closed)return;
        dispose();
        if(index>=choices.length){
            Log.w(TAG,"All music candidates failed: "+lastError);return;
        }
        Source source=choices[index++];
        currentAsset=source.name;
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
            candidate.setRepeatMode(Player.REPEAT_MODE_ONE);
            candidate.setVolume(volume*MUSIC_BUS);
            candidate.addListener(new Player.Listener(){
                @Override public void onPlaybackStateChanged(int state){
                    if(player!=candidate||closed)return;
                    main.removeCallbacks(timeout);
                    if(state==Player.STATE_BUFFERING)main.postDelayed(timeout,TIMEOUT_MS);
                    if(state==Player.STATE_READY){
                        lastError="";
                        Log.i(TAG,"Ready "+currentAsset+" duration="+candidate.getDuration());
                    }
                }
                @Override public void onIsPlayingChanged(boolean playing){
                    if(player==candidate&&!closed)Log.i(TAG,"Playing="+playing+" "+currentAsset);
                }
                @Override public void onPlayerError(PlaybackException error){
                    if(player==candidate&&!closed)fail(error.getErrorCodeName());
                }
            });
            candidate.setMediaItem(MediaItem.fromUri(source.uri));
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
            player.setVolume(volume*MUSIC_BUS);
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
                +"\nMusic "+Math.round(volume*100)+"% · allowed="+allowed
                +"\nDynamics "+(leveling?(processor!=null&&processor.isProcessing()?"ACTIVE":"WAITING"):"OFF")
                +(lastError.isEmpty()?"":"\n"+lastError);
    }
    private void dispose(){
        main.removeCallbacks(timeout);main.removeCallbacks(next);
        ExoPlayer old=player;player=null;processor=null;
        if(old!=null)try{old.release();}catch(RuntimeException ignored){}
    }
    void close(){if(!closed){closed=true;allowed=false;dispose();}}
}
