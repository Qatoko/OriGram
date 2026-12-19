package org.telegram.ui.minigames;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.IOException;

/** Local streaming music, with a fallback for compressed APK assets. */
final class CvsMusic {
    enum Track {
        MENU("menu"), BATTLE("battle"), BATTLE_ALT("battle_alt"),
        BOSS("boss"), NIGHT("night"), FOG("fog"), WATER("water"),
        SHOP("shop"), FINALE("finale");
        final String file;
        Track(String file) { this.file=file; }
    }

    private static final String DIR="origram/cvs/music/", TAG="OriGramPvSMusic";
    private static final int FADE_MS=900, TICK_MS=45;
    private static final String[] EXT={".ogg",".mp3"};
    private final AssetManager assets;
    private final File cache;
    private final Handler main=new Handler(Looper.getMainLooper());
    private Track desired;
    private MediaPlayer current,outgoing,pending;
    private volatile int generation;
    private volatile boolean closed;
    private boolean allowed,playing;
    private float volume=.42f,fade=1f;
    private final Runnable tick=new Runnable() {
        @Override public void run() {
            if(closed || !playing || current==null)return;
            fade=Math.min(1f,fade+(float)TICK_MS/FADE_MS);
            applyGains();
            if(fade>=1f){release(outgoing);outgoing=null;}
            else main.postDelayed(this,TICK_MS);
        }
    };

    CvsMusic(Context context) {
        Context app=context.getApplicationContext();
        assets=app.getAssets();cache=app.getCacheDir();
    }

    void select(Track track) {
        if(closed || desired==track)return;
        desired=track;
        int ticket=++generation;
        release(pending);pending=null;
        // The supplied finale recording is the boss fallback until a dedicated theme exists.
        Track[] choices=track==Track.BOSS?new Track[]{Track.BOSS,Track.FINALE,Track.BATTLE}
                :track==Track.MENU?new Track[]{Track.MENU,Track.BATTLE}
                :track==Track.BATTLE?new Track[]{Track.BATTLE,Track.MENU}
                :new Track[]{track,Track.BATTLE,Track.MENU};
        attempt(choices,0,ticket);
    }

    private void attempt(Track[] choices,int index,int ticket) {
        if(closed || ticket!=generation)return;
        if(index>=choices.length*EXT.length) {
            Log.w(TAG,"No playable music for "+desired);
            return; // Keep existing music if a new scene track is missing.
        }
        String asset=DIR+choices[index/EXT.length].file+EXT[index%EXT.length];
        MediaPlayer candidate=null;
        try(AssetFileDescriptor fd=assets.openFd(asset)) {
            candidate=newPlayer();
            candidate.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
            prepare(candidate,choices,index,ticket,asset);
            return;
        } catch(IOException | RuntimeException error) {
            release(candidate);
        }
        // openFd fails for compressed assets. Copy off the UI thread, then
        // open a seekable descriptor. The temporary file is always deleted.
        new Thread(() -> {
            File tmp=null;
            try(InputStream in=assets.open(asset)) {
                if(closed || ticket!=generation)return;
                tmp=File.createTempFile("pvs-music-",".audio",cache);
                try(FileOutputStream out=new FileOutputStream(tmp)) {
                    byte[] bytes=new byte[32768];int n;
                    while((n=in.read(bytes))!=-1) {
                        if(closed || ticket!=generation)return;
                        out.write(bytes,0,n);
                    }
                }
                final File ready=tmp;
                if(main.post(() -> {
                    MediaPlayer mp=null;
                    try(FileInputStream source=new FileInputStream(ready)) {
                        if(closed || ticket!=generation)return;
                        mp=newPlayer();
                        mp.setDataSource(source.getFD());
                        prepare(mp,choices,index,ticket,asset);
                    } catch(IOException | RuntimeException error) {
                        release(mp);
                        Log.w(TAG,"Cannot open "+asset,error);
                        attempt(choices,index+1,ticket);
                    } finally { ready.delete(); }
                }))tmp=null;
            } catch(IOException | RuntimeException error) {
                main.post(() -> attempt(choices,index+1,ticket));
            } finally {if(tmp!=null)tmp.delete();}
        },"PvS-music-asset").start();
    }

    private static MediaPlayer newPlayer() {
        MediaPlayer mp=new MediaPlayer();
        try {
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            return mp;
        } catch(RuntimeException e) {release(mp);throw e;}
    }

    private void prepare(MediaPlayer mp,Track[] choices,int index,int ticket,String asset) {
        pending=mp;
        mp.setOnPreparedListener(player -> {
            if(closed || ticket!=generation || pending!=player)return;
            pending=null;
            try { player.setLooping(true);player.setVolume(0,0); }
            catch(RuntimeException error) {
                release(player);attempt(choices,index+1,ticket);return;
            }
            release(outgoing);outgoing=current;current=player;fade=outgoing==null?1:0;
            applyGains();sync();
            Log.d(TAG,"Prepared "+asset);
        });
        mp.setOnErrorListener((player,what,extra) -> {
            Log.w(TAG,"Playback error "+asset+" "+what+"/"+extra);
            if(player==pending) {
                pending=null;release(player);attempt(choices,index+1,ticket);
            } else if(player==outgoing) {outgoing=null;release(player);}
            else if(player==current) {
                current=outgoing;outgoing=null;fade=1;release(player);
                applyGains();sync();
                if(ticket==generation && pending==null)attempt(choices,index+1,ticket);
            }
            return true;
        });
        try {mp.prepareAsync();}
        catch(RuntimeException error) {
            pending=null;release(mp);Log.w(TAG,"Prepare failed "+asset,error);
            attempt(choices,index+1,ticket);
        }
    }

    void setAllowed(boolean value){if(!closed){allowed=value;sync();}}
    void setVolume(float value){if(!closed){volume=CvsSkeleton.clamp01(value);applyGains();sync();}}

    private void sync() {
        main.removeCallbacks(tick);
        playing=allowed && volume>0 && !closed && current!=null;
        if(!playing){pause(current);pause(outgoing);return;}
        if(!start(current)) {
            release(current);current=outgoing;outgoing=null;fade=1;
            if(current==null || !start(current)){clearPlaying();return;}
            applyGains();
        }
        if(outgoing!=null && !start(outgoing)){release(outgoing);outgoing=null;}
        if(fade<1)main.postDelayed(tick,TICK_MS);
    }
    private void applyGains(){gain(current,volume*fade);gain(outgoing,volume*(1-fade));}
    private static void gain(MediaPlayer mp,float value){if(mp!=null)try{mp.setVolume(value,value);}catch(RuntimeException ignored){}}
    private static boolean start(MediaPlayer mp){
        if(mp==null)return false;
        try{if(!mp.isPlaying())mp.start();return true;}
        catch(RuntimeException error){Log.w(TAG,"Start failed",error);return false;}
    }
    private static void pause(MediaPlayer mp){if(mp!=null)try{if(mp.isPlaying())mp.pause();}catch(RuntimeException ignored){}}
    private static void release(MediaPlayer mp){if(mp!=null)try{mp.release();}catch(RuntimeException ignored){}}
    private void clearPlaying(){
        main.removeCallbacks(tick);playing=false;
        release(current);release(outgoing);current=outgoing=null;fade=1;
    }
    void close(){
        if(closed)return;
        closed=true;generation++;allowed=false;
        release(pending);pending=null;clearPlaying();
    }
}
