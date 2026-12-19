package org.telegram.ui.minigames;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** One instance per battle. All SoundPool/focus calls on the main thread;
 * the tiny generated WAV bank is prepared off the UI thread, then handed off.
 * No pending playback is queued while paused, loading or without audio focus. */
final class CvsAudio {
    private static final int MAX_STREAMS=6;
    private static final CvsSoundCue[] CUES=CvsSoundCue.values();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final AudioManager manager;
    private final CvsSoundGate gate=new CvsSoundGate();
    private final int[] samples=new int[CUES.length];
    private final boolean[] loaded=new boolean[CUES.length];
    // At 24 ms minimum spacing, 32 handles cover all <=620 ms samples.
    // SoundPool independently caps actual concurrent playback at six.
    private final int[] streams=new int[32];
    private int streamCursor, cueCursor;
    private SoundPool pool;
    private File bank;
    private volatile boolean closed;
    private boolean requested, focused, focusHeld;
    private float volume=.65f;
    private final AudioManager.OnAudioFocusChangeListener focusListener=change -> {
        if(Looper.myLooper()==Looper.getMainLooper()) onFocus(change);
        else main.post(() -> onFocus(change));
    };

    CvsAudio(Context context) {
        Context app=context.getApplicationContext();
        manager=(AudioManager)app.getSystemService(Context.AUDIO_SERVICE);
        try {
            pool=new SoundPool.Builder().setMaxStreams(MAX_STREAMS)
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .build();
            pool.setOnLoadCompleteListener((sp,id,status) -> {
                if(closed || sp!=pool || status!=0) return;
                for(int i=0;i<samples.length;i++) if(samples[i]==id) loaded[i]=true;
            });
            File cache=app.getCacheDir();
            new Thread(() -> prepare(cache),"CvS-audio-bank").start();
        } catch(RuntimeException ignored) {
            if(pool!=null) pool.release();
            pool=null;
        }
    }

    private void prepare(File cache) {
        File dir=null;
        boolean handedOff=false;
        try {
            dir=File.createTempFile("cvs-audio-",".tmp",cache);
            if(!dir.delete() || !dir.mkdir()) return;
            for(CvsSoundCue cue:CUES) {
                if(closed) return;
                try(FileOutputStream out=new FileOutputStream(file(dir,cue))) {
                    CvsSoundSynth.write(cue,out);
                }
            }
            if(closed) return;
            final File ready=dir;
            handedOff=main.post(() -> load(ready));
        } catch(IOException | RuntimeException ignored) {
            // Audio is optional; a cache error cannot prevent gameplay.
        } finally {
            if(!handedOff) deleteBank(dir);
        }
    }
    private static File file(File dir,CvsSoundCue cue) { return new File(dir,cue.name()+".wav"); }
    private static void deleteBank(File dir) {
        if(dir==null)return;
        if(dir.isDirectory()) {
            File[] files=dir.listFiles();
            if(files!=null) for(File f:files) f.delete();
        }
        dir.delete();
    }
    private void load(File dir) {
        if(closed || pool==null) { deleteBank(dir);return; }
        bank=dir;
        for(CvsSoundCue cue:CUES) {
            try { samples[cue.ordinal()]=pool.load(file(dir,cue).getAbsolutePath(),cue.priority); }
            catch(RuntimeException ignored) { samples[cue.ordinal()]=0; }
        }
    }

    void setRunning(boolean running) {
        if(closed || requested==running)return;
        requested=running;
        if(!running) {
            focused=false;stopStreams();abandonFocus();return;
        }
        gate.reset();
        if(pool==null || manager==null || volume<=0)return;
        try {
            focusHeld=manager.requestAudioFocus(focusListener,AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
            focused=focusHeld;
        } catch(RuntimeException ignored) { focused=false;focusHeld=false; }
    }

    private void onFocus(int change) {
        if(closed || !requested || !focusHeld)return;
        if(change==AudioManager.AUDIOFOCUS_GAIN) {
            focused=true;gate.reset();
        } else {
            focused=false;stopStreams();
            if(change==AudioManager.AUDIOFOCUS_LOSS) abandonFocus();
        }
    }
    private void abandonFocus() {
        if(focusHeld && manager!=null) {
            focusHeld=false;
            try { manager.abandonAudioFocus(focusListener); } catch(RuntimeException ignored) {}
        }
    }

    void setVolume(float value) {
        volume=CvsSkeleton.clamp01(value);
        if(volume==0) {
            stopStreams();focused=false;abandonFocus();
        } else if(requested && !focusHeld) {
            requested=false;setRunning(true);
        }
    }

    void play(CvsSoundCue cue) { tryPlay(cue); }

    void playBatch(long mask) {
        while(mask!=0) {
            CvsSoundCue cue=CvsSoundEvents.highest(mask,cueCursor);
            if(cue==null) return;
            if(tryPlay(cue)) {
                cueCursor=(cue.ordinal()+1)%CUES.length;
                return;
            }
            mask &= ~CvsSoundEvents.bit(cue);
        }
    }

    private boolean tryPlay(CvsSoundCue cue) {
        int i=cue.ordinal();
        if(closed || !requested || !focused || pool==null || volume<=0 || !loaded[i])return false;
        if(!gate.allow(cue,SystemClock.elapsedRealtime()))return false;
        try {
            // SoundPool itself bounds and prioritizes simultaneous streams.
            int id=pool.play(samples[i],volume,volume,cue.priority,0,1f);
            if(id!=0) {
                int slot=streamCursor;
                streamCursor=(streamCursor+1)%streams.length;
                // Keep every tracked live stream stoppable on pause. Older
                // handles may already be finished; stopping them is harmless.
                if(streams[slot]!=0)pool.stop(streams[slot]);
                streams[slot]=id;
                return true;
            }
        } catch(RuntimeException ignored) {}
        return false;
    }
    private void stopStreams() {
        if(pool!=null) for(int id:streams) if(id!=0) {
            try { pool.stop(id); } catch(RuntimeException ignored) {}
        }
        java.util.Arrays.fill(streams,0);streamCursor=0;
    }
    void close() {
        if(closed)return;
        closed=true;requested=false;focused=false;
        stopStreams();abandonFocus();
        if(pool!=null) {
            pool.setOnLoadCompleteListener(null);
            pool.release();pool=null;
        }
        deleteBank(bank);bank=null;
        // An in-flight worker checks closed and cleans up its own directory.
    }
}
