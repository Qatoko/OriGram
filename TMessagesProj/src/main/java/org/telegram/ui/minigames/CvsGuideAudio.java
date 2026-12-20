package org.telegram.ui.minigames;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;

/** The approved character recordings have their own single-voice bus.
 * No generated substitute, no focus request, no queued sound from an old screen. */
final class CvsGuideAudio {
    private static final String[] ASSETS={"origram/guide_audio/pasha_mumble_2.mp3","origram/guide_audio/rks_speech.mp3"};
    private final Handler main=new Handler(Looper.getMainLooper());
    private final int[] samples=new int[ASSETS.length];
    private final boolean[] ready=new boolean[ASSETS.length];
    private SoundPool pool;
    private Object owner;
    private int stream;
    private boolean paused,looping;
    private float volume=1;
    private final Runnable timeout=this::stop;
    CvsGuideAudio(Context context){
        try{
            pool=new SoundPool.Builder().setMaxStreams(1)
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
            pool.setOnLoadCompleteListener((sp,id,status)->{
                if(sp!=pool)return;
                for(int i=0;i<samples.length;i++)if(samples[i]==id)ready[i]=status==0;
            });
            for(int i=0;i<ASSETS.length;i++){
                try(AssetFileDescriptor fd=context.getAssets().openFd(ASSETS[i])){
                    samples[i]=pool.load(fd,1);
                }catch(java.io.IOException|RuntimeException missing){
                    android.util.Log.w("OriGramGuideAudio","Unavailable approved clip: "+ASSETS[i]);
                }
            }
        }catch(RuntimeException unavailable){close();}
    }
    void setVolume(float value){
        volume=Math.max(0,Math.min(1,value));
        if(volume==0){stop();return;}
        if(pool!=null&&stream!=0)try{pool.setVolume(stream,gain(),gain());}catch(RuntimeException ignored){}
    }
    private float gain(){return volume*.66f;}
    private static float rate(CvsGuideView.Pose pose){
        if(pose==CvsGuideView.Pose.HAPPY||pose==CvsGuideView.Pose.FLEX)return 1.06f;
        if(pose==CvsGuideView.Pose.SERIOUS)return .92f;
        if(pose==CvsGuideView.Pose.POINT)return 1.02f;
        return 1f;
    }
    boolean play(Object token,CvsCampaign mentor,CvsGuideView.Pose pose,boolean loop,int durationMs){
        if(pool==null||volume<=0||token==null||mentor==null)return false;
        int i=mentor==CvsCampaign.CHATS?0:1;
        if(!ready[i])return false;
        if(loop&&looping&&owner==token&&stream!=0){
            try{
                pool.setRate(stream,rate(pose));
                if(paused){pool.resume(stream);paused=false;}
                return true;
            }catch(RuntimeException ignored){stop();return false;}
        }
        stop();
        try{
            stream=pool.play(samples[i],gain(),gain(),1,loop?-1:0,rate(pose));
            if(stream==0)return false;
            owner=token;looping=loop;
            if(!loop&&durationMs>0)main.postDelayed(timeout,durationMs);
            return true;
        }catch(RuntimeException ignored){stop();return false;}
    }
    void pause(Object token){
        if(pool==null||owner!=token||stream==0||paused)return;
        try{pool.pause(stream);paused=true;}catch(RuntimeException ignored){stop();}
    }
    void stop(Object token){if(owner==token)stop();}
    void stop(){
        main.removeCallbacks(timeout);
        if(pool!=null&&stream!=0)try{pool.stop(stream);}catch(RuntimeException ignored){}
        stream=0;owner=null;paused=false;looping=false;
    }
    void close(){
        stop();
        if(pool!=null){pool.setOnLoadCompleteListener(null);pool.release();pool=null;}
    }
}
