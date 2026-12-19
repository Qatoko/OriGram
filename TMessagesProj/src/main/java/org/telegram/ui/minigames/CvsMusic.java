package org.telegram.ui.minigames;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import java.io.IOException;

/** Local streaming music. At most two prepared players and one pending prepare;
 * all callbacks and transitions are on main. No independent audio focus. */
final class CvsMusic {
    enum Track {
        MENU("menu"), BATTLE("battle"), BATTLE_ALT("battle_alt"),
        BOSS("boss"), NIGHT("night"), FOG("fog"), WATER("water"),
        SHOP("shop"), FINALE("finale");
        final String file;
        Track(String file) { this.file=file; }
    }

    private static final String DIR="origram/cvs/music/";
    private static final int FADE_MS=900, TICK_MS=45;
    private static final String[] EXT={".ogg",".mp3"};
    private final AssetManager assets;
    private final Handler main=new Handler(Looper.getMainLooper());
    private Track desired;
    private MediaPlayer current, outgoing, pending;
    private boolean closed, allowed, playing;
    private float volume=.42f, fade=1f;
    private final Runnable tick=new Runnable() {
        @Override public void run() {
            if(closed || !playing || current==null) return;
            fade=Math.min(1f,fade+(float)TICK_MS/FADE_MS);
            applyGains();
            if(fade>=1f) { release(outgoing);outgoing=null; }
            else main.postDelayed(this,TICK_MS);
        }
    };

    CvsMusic(Context context) { assets=context.getApplicationContext().getAssets(); }

    void select(Track track) {
        if(closed || desired==track)return;
        desired=track;
        release(pending);pending=null;
        // A missing boss/alternate theme keeps the current battle music.
        // Missing ordinary scene music never blocks gameplay.
        MediaPlayer candidate=open(track);
        if(candidate==null) {
            if(track!=Track.BOSS && track!=Track.BATTLE_ALT) clearPlaying();
            return;
        }
        pending=candidate;
        candidate.setOnPreparedListener(mp -> {
            if(closed || pending!=mp)return;
            pending=null;
            // Do not pile up players when scenes change rapidly.
            release(outgoing);outgoing=current;current=mp;fade=0;
            applyGains();sync();
        });
        candidate.setOnErrorListener((mp,what,extra) -> {
            if(mp==pending) { pending=null;release(mp); }
            else if(mp==outgoing) { outgoing=null;release(mp); }
            else if(mp==current) {
                current=outgoing;outgoing=null;fade=1;release(mp);
                applyGains();sync();
            }
            return true;
        });
        try { candidate.prepareAsync(); }
        catch(RuntimeException ignored) { pending=null;release(candidate); }
    }

    private MediaPlayer open(Track track) {
        for(String extension:EXT) {
            MediaPlayer mp=null;
            try(AssetFileDescriptor fd=assets.openFd(DIR+track.file+extension)) {
                mp=new MediaPlayer();
                mp.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
                mp.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
                mp.setLooping(true);
                mp.setVolume(0,0);
                return mp;
            } catch(IOException | RuntimeException ignored) { release(mp); }
        }
        return null;
    }

    void setAllowed(boolean value) {
        if(closed)return;
        allowed=value;sync();
    }
    void setVolume(float value) {
        if(closed)return;
        volume=CvsSkeleton.clamp01(value);applyGains();sync();
    }

    private void sync() {
        main.removeCallbacks(tick);
        playing=allowed && volume>0 && !closed && current!=null;
        if(!playing) { pause(current);pause(outgoing);return; }
        if(!start(current)) {
            release(current);current=outgoing;outgoing=null;fade=1;
            if(current==null || !start(current)) { clearPlaying();return; }
            applyGains();
        }
        if(outgoing!=null && !start(outgoing)) { release(outgoing);outgoing=null; }
        if(fade<1)main.postDelayed(tick,TICK_MS);
    }

    private void applyGains() {
        gain(current,volume*fade);
        gain(outgoing,volume*(1-fade));
    }
    private static void gain(MediaPlayer mp,float value) {
        if(mp!=null)try { mp.setVolume(value,value); } catch(RuntimeException ignored) {}
    }
    private static boolean start(MediaPlayer mp) {
        if(mp==null)return false;
        try { if(!mp.isPlaying())mp.start();return true; }
        catch(RuntimeException ignored) { return false; }
    }
    private static void pause(MediaPlayer mp) {
        if(mp!=null)try { if(mp.isPlaying())mp.pause(); } catch(RuntimeException ignored) {}
    }
    private static void release(MediaPlayer mp) {
        if(mp!=null)try { mp.release(); } catch(RuntimeException ignored) {}
    }
    private void clearPlaying() {
        main.removeCallbacks(tick);playing=false;
        release(current);release(outgoing);current=outgoing=null;fade=1;
    }
    void close() {
        if(closed)return;
        closed=true;allowed=false;
        release(pending);pending=null;clearPlaying();
    }
}
