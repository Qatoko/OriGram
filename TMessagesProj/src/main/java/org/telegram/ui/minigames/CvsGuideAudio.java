package org.telegram.ui.minigames;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.io.FileOutputStream;

/** One synthesized mentor voice at a time. Generate the small phoneme bank
 * off the UI thread; never load or loop an entire recorded utterance. */
final class CvsGuideAudio {
    private final Handler main=new Handler(Looper.getMainLooper());
    private final int[] samples=new int[CvsGuideSpeech.VOWELS*2];
    private final boolean[] ready=new boolean[samples.length];
    private SoundPool pool;
    private Object owner;
    private int stream;
    private volatile boolean closed;
    private float volume=1;
    private CvsGuideSpeech.Step[] reaction;
    private int reactionIndex;
    private CvsCampaign reactionMentor;
    private long reactionDeadline;
    private final Runnable tick=new Runnable(){
        @Override public void run(){
            if(closed||owner==null||reaction==null)return;
            if(reactionIndex>=reaction.length||android.os.SystemClock.uptimeMillis()>=reactionDeadline){stop();return;}
            CvsGuideSpeech.Step step=reaction[reactionIndex++];
            if(step.vowel>=0)note(owner,reactionMentor,step.vowel,step.rate);
            main.postDelayed(this,step.delay);
        }
    };
    CvsGuideAudio(Context context){
        try{
            pool=new SoundPool.Builder().setMaxStreams(1)
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
            pool.setOnLoadCompleteListener((sp,id,status)->{
                if(sp!=pool||closed)return;
                for(int i=0;i<samples.length;i++)if(samples[i]==id)ready[i]=status==0;
            });
            File cache=context.getCacheDir();
            new Thread(()->generate(cache),"PvS-guide-phonemes").start();
        }catch(RuntimeException unavailable){close();}
    }
    private void generate(File cache){
        for(int i=0;i<samples.length&&!closed;i++){
            File f=null;
            try{
                f=File.createTempFile("pvs-guide-", ".wav",cache);
                try(FileOutputStream out=new FileOutputStream(f)){CvsGuideSynth.write(i<CvsGuideSpeech.VOWELS,i%CvsGuideSpeech.VOWELS,out);}
                final int index=i;final File sample=f;
                main.post(()->{
                    try{if(!closed&&pool!=null)samples[index]=pool.load(sample.getAbsolutePath(),1);}
                    catch(RuntimeException ignored){}
                    finally{sample.delete();}
                });
            }catch(java.io.IOException|RuntimeException error){if(f!=null)f.delete();}
        }
    }
    void setVolume(float value){
        volume=Math.max(0,Math.min(1,value));
        if(volume==0){stop();return;}
        if(pool!=null&&stream!=0)try{pool.setVolume(stream,gain(),gain());}catch(RuntimeException ignored){}
    }
    private float gain(){return volume*.66f;}
    static int mood(CvsGuideView.Pose pose){
        return pose==CvsGuideView.Pose.HAPPY||pose==CvsGuideView.Pose.FLEX?1:pose==CvsGuideView.Pose.SERIOUS?-1:0;
    }
    boolean note(Object token,CvsCampaign mentor,int vowel,float rate){
        if(closed||pool==null||volume<=0||token==null||mentor==null||vowel<0||vowel>=CvsGuideSpeech.VOWELS)return false;
        int i=(mentor==CvsCampaign.CHATS?0:CvsGuideSpeech.VOWELS)+vowel;
        if(!ready[i])return false;
        if(owner!=token){stop();owner=token;}
        try{
            if(stream!=0)pool.stop(stream);
            stream=pool.play(samples[i],gain(),gain(),1,0,Math.max(.76f,Math.min(1.33f,rate)));
            return stream!=0;
        }catch(RuntimeException ignored){stream=0;return false;}
    }
    boolean react(Object token,CvsCampaign mentor,CvsGuideView.Pose pose,String text,int durationMs){
        if(closed||pool==null||volume<=0||token==null||mentor==null||text==null||text.isEmpty())return false;
        int offset=mentor==CvsCampaign.CHATS?0:CvsGuideSpeech.VOWELS;
        boolean any=false;for(int i=0;i<CvsGuideSpeech.VOWELS;i++)any|=ready[offset+i];
        if(!any)return false;
        stop();owner=token;reactionMentor=mentor;reaction=CvsGuideSpeech.plan(text,mentor==CvsCampaign.CHATS,mood(pose));
        reactionIndex=0;reactionDeadline=android.os.SystemClock.uptimeMillis()+Math.max(1,durationMs);main.post(tick);return true;
    }
    void stop(Object token){if(owner==token)stop();}
    void stop(){
        main.removeCallbacks(tick);
        if(pool!=null&&stream!=0)try{pool.stop(stream);}catch(RuntimeException ignored){}
        stream=0;owner=null;reaction=null;
    }
    void close(){
        closed=true;stop();
        if(pool!=null){pool.setOnLoadCompleteListener(null);pool.release();pool=null;}
    }
}
