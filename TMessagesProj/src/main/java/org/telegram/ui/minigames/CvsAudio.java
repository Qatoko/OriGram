package org.telegram.ui.minigames;

import android.content.Context;
import android.content.res.AssetManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Random;

/** One instance per battle. All SoundPool/focus calls on the main thread;
 * the optional local OGG variants and generated fallback WAV bank are prepared
 * off the UI thread, then handed off.
 * No pending playback is queued while paused, loading or without audio focus. */
final class CvsAudio {
    private static final int MAX_STREAMS=6;
    private static final CvsSoundCue[] CUES=CvsSoundCue.values();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final AudioManager manager;
    private final CvsMusic music;
    private final CvsAmbience ambience;
    private float ambienceVolume=CvsAudioBalance.DEFAULT_AMBIENCE/100f;
    private float musicVolume=CvsAudioBalance.DEFAULT_MUSIC/100f;
    private final CvsSoundGate gate=new CvsSoundGate();
    private final CvsSoundGate resourceGate=new CvsSoundGate();
    private static final long RESOURCE_MASK=resourceMask();
    private static long resourceMask(){
        long mask=0;
        for(CvsSoundCue cue:CUES)if(cue.resourceEvent())mask|=CvsSoundEvents.bit(cue);
        return mask;
    }
    private void resetGates(){gate.reset();resourceGate.reset();}
    private static final String ASSET_DIR="origram/cvs/sfx";
    private static final int VARIANTS=3, STRIDE=VARIANTS+1, MAX_ASSET_BYTES=256*1024;
    private final int[] samples=new int[CUES.length*STRIDE];
    private final boolean[] loaded=new boolean[samples.length];
    private final float[] sampleGain=new float[samples.length];
    private final boolean[] externalSample=new boolean[samples.length];
    private final int[] nextVariant=new int[CUES.length];
    private final Random variation=new Random();
    // At 24 ms minimum spacing, 32 handles cover all <=620 ms samples.
    // SoundPool independently caps actual concurrent playback at six.
    private final int[] streams=new int[32];
    private int streamCursor, cueCursor;
    private SoundPool pool;
    private final Context app;
    private int bankGeneration, loadErrors, playErrors, played;
    private boolean preparingBank;
    private String effectsError="";
    private File bank;
    private final java.util.EnumSet<CvsSoundCue> prepared=java.util.EnumSet.noneOf(CvsSoundCue.class);
    private int decoding;
    private java.util.EnumSet<CvsSoundCue> battleCues;
    void installed(java.util.Collection<org.telegram.messenger.OriGramMusicCatalog.Song> songs){music.installed(songs);}
    boolean ready(java.util.EnumSet<CvsSoundCue> required){
        battleCues=required;
        if(volume<=0||pool==null||closed)return true;
        if(preparingBank||decoding>0)return false;
        if(prepared.containsAll(required))return true;
        prepareMissing();
        return false;
    }
    private void prepareMissing(){
        java.util.EnumSet<CvsSoundCue> missing=battleCues.clone();
        missing.removeAll(prepared);
        prepareAsync(missing,bankGeneration);
    }
    private void prepareAsync(java.util.EnumSet<CvsSoundCue> cues,int generation){
        preparingBank=true;
        prepared.addAll(cues);
        File cache=app.getCacheDir();
        new Thread(()->prepare(cache,app.getAssets(),generation,cues),"CvS-audio-bank").start();
    }
    private volatile boolean closed;
    private boolean requested, focused, focusHeld,effectsAllowed;
    private android.media.AudioFocusRequest focusRequest;
    private int focusRetries;
    private final Runnable retryFocus=()->{if(requested&&!focusHeld&&!closed)requestFocus();};
    private float volume=CvsAudioBalance.DEFAULT_EFFECTS/100f;
    private final AudioManager.OnAudioFocusChangeListener focusListener=change -> {
        if(Looper.myLooper()==Looper.getMainLooper()) onFocus(change);
        else main.post(() -> onFocus(change));
    };

    CvsAudio(Context context) {
        app=context.getApplicationContext();
        manager=(AudioManager)app.getSystemService(Context.AUDIO_SERVICE);
        music=new CvsMusic(app);
        ambience=new CvsAmbience(app);
        startBank();
    }

    private void startBank(){
        final int generation=++bankGeneration;
        preparingBank=true;
        try {
            pool=new SoundPool.Builder().setMaxStreams(MAX_STREAMS)
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .build();
            pool.setOnLoadCompleteListener((sp,id,status) -> {
                if(closed || sp!=pool)return;
                for(int i=0;i<samples.length;i++) if(samples[i]==id){
                    decoding=Math.max(0,decoding-1);loaded[i]=status==0;
                    if(status!=0){loadErrors++;effectsError="decode "+CUES[i/STRIDE].name()+": "+status;}
                    break;
                }
            });
            prepareAsync(prepared.isEmpty()?java.util.EnumSet.of(CvsSoundCue.SELECT,CvsSoundCue.COLLECT):prepared.clone(),generation);
        } catch(RuntimeException error) {
            if(pool!=null) pool.release();
            pool=null;preparingBank=false;effectsError=error.getClass().getSimpleName();
        }
    }

    private void prepare(File cache,AssetManager assets,int generation,java.util.EnumSet<CvsSoundCue> cues) {
        File dir=null;
        boolean handedOff=false;
        try {
            dir=File.createTempFile("cvs-audio-",".tmp",cache);
            if(!dir.delete() || !dir.mkdir()) return;
            java.util.HashSet<String> available=new java.util.HashSet<>();
            try {
                String[] entries=assets.list(ASSET_DIR);
                if(entries!=null) java.util.Collections.addAll(available,entries);
            } catch(IOException | RuntimeException ignored) {}
            byte[] buffer=new byte[8192];
            float[] gains=new float[samples.length];
            java.util.Arrays.fill(gains,1f);
            boolean[] externalFlags=new boolean[samples.length];
            File externalRoot=org.telegram.messenger.OriGramPvSPacks.directory(app,org.telegram.messenger.OriGramPvSPacks.Pack.EFFECTS);
            for(CvsSoundCue cue:cues) {
                if(closed) return;
                // Keep a fallback even if an optional asset cannot be decoded.
                try(FileOutputStream out=new FileOutputStream(file(dir,cue))) {
                    CvsSoundSynth.write(cue,out);
                }
                // The resource chimes are intentionally synthesized; old
                // packaged variants have a sharper envelope and must not override them.
                if(cue.resourceChime()) {
                    for(int v=0;v<VARIANTS;v++) {
                        if(closed)return;
                        try(FileOutputStream out=new FileOutputStream(resourceVariant(dir,cue,v))) {
                            CvsSoundSynth.write(cue,out,v+1);
                        }
                    }
                    continue;
                }
                java.util.List<CvsRecordedAudio.Sample> curated=externalRoot==null?java.util.Collections.emptyList():
                        CvsRecordedAudio.variants(externalRoot,cue);
                java.util.List<File> external=curated.isEmpty()?externalVariants(cue):java.util.Collections.emptyList();
                boolean copiedExternal=false;
                int index=cue.ordinal()*STRIDE;
                for(int v=0;v<VARIANTS;v++) {
                    if(closed)return;
                    String name=variantName(cue,v);
                    File target=new File(dir,name);
                    if(v<curated.size()){
                        CvsRecordedAudio.Sample sample=curated.get(v);
                        copyExternalVariant(sample.file,target,buffer);
                        if(target.isFile())gains[index+1+v]=sample.gain;
                    }else if(v<external.size()){
                        copyExternalVariant(external.get(v),target,buffer);
                        if(target.isFile()&&!cue.spawn())gains[index+1+v]=.65f;
                    }
                    if(target.isFile()){externalFlags[index+1+v]=true;copiedExternal=true;}
                }
                // Do not mix the new sound identity with unrelated older samples.
                if(!copiedExternal)for(int v=0;v<VARIANTS;v++){
                    if(closed)return;
                    String name=variantName(cue,v);
                    if(available.contains(name))copyVariant(assets,name,new File(dir,name),buffer);
                }
            }
            if(closed) return;
            final File ready=dir;
            handedOff=main.post(() -> {
                if(closed||generation!=bankGeneration){deleteBank(ready);return;}
                load(ready,cues,gains,externalFlags);preparingBank=false;
                if(battleCues!=null&&volume>0&&!prepared.containsAll(battleCues))prepareMissing();
            });
        } catch(IOException | RuntimeException error) {
            final String message=error.getClass().getSimpleName();
            main.post(()->{if(!closed&&generation==bankGeneration)effectsError=message;});
        } finally {
            if(!handedOff){
                deleteBank(dir);
                main.post(()->{if(!closed&&generation==bankGeneration){preparingBank=false;if(effectsError.isEmpty())effectsError="bank preparation failed";}});
            }
        }
    }
    private static File resourceVariant(File dir,CvsSoundCue cue,int variant) {
        return new File(dir,cue.name()+"_soft_"+variant+".wav");
    }
    private static File file(File dir,CvsSoundCue cue) { return new File(dir,cue.name()+".wav"); }
    private static String variantName(CvsSoundCue cue,int variant) { return cue.name()+"_"+variant+".ogg"; }
    private java.util.List<File> externalVariants(CvsSoundCue cue){
        File root=org.telegram.messenger.OriGramPvSPacks.directory(app,org.telegram.messenger.OriGramPvSPacks.Pack.EFFECTS);
        if(root==null)return java.util.Collections.emptyList();
        if(cue.spawn())return CvsSpawnAudio.variants(root,cue);
        String event;
        switch(cue){
            case IMPACT:event="bot_hit_light";break;
            case ARMOR_HIT:event="bot_armor";break;
            case ARMOR_BREAK:event="bot_hit_heavy";break;
            case BOT_DOWN:event="bot_hit_medium";break;
            default:return java.util.Collections.emptyList();
        }
        File[] list=new File(root,"sfx/"+event).listFiles(f->f.isFile()&&f.getName().endsWith(".ogg")
                &&f.length()>0&&f.length()<=MAX_ASSET_BYTES);
        if(list==null)return java.util.Collections.emptyList();
        java.util.List<File> result=java.util.Arrays.asList(list);
        java.util.Collections.shuffle(result);
        return result;
    }
    private void copyExternalVariant(File source,File destination,byte[] buffer){
        boolean complete=false;
        try(InputStream in=new FileInputStream(source);FileOutputStream out=new FileOutputStream(destination)){
            int size=0,n;
            while((n=in.read(buffer))!=-1){
                size+=n;if(closed||size>MAX_ASSET_BYTES)return;out.write(buffer,0,n);
            }
            complete=size>0&&size==source.length();
        }catch(IOException|RuntimeException ignored){}
        finally{if(!complete)destination.delete();}
    }
    private void copyVariant(AssetManager assets,String name,File destination,byte[] buffer) {
        boolean complete=false;
        try(InputStream in=assets.open(ASSET_DIR+"/"+name);
            FileOutputStream out=new FileOutputStream(destination)) {
            int size=0,n;
            while((n=in.read(buffer))!=-1) {
                size+=n;
                if(closed || size>MAX_ASSET_BYTES)return;
                out.write(buffer,0,n);
            }
            complete=size>0;
        } catch(IOException | RuntimeException ignored) {
            complete=false;
        } finally {
            if(!complete)destination.delete();
        }
    }
    private static void deleteBank(File dir) {
        if(dir==null)return;
        if(dir.isDirectory()) {
            File[] files=dir.listFiles();
            if(files!=null) for(File f:files) f.delete();
        }
        dir.delete();
    }
    private void load(File dir,java.util.EnumSet<CvsSoundCue> cues,float[] gains,boolean[] externalFlags) {
        if(closed || pool==null) { deleteBank(dir);return; }
        // SoundPool retains its own descriptor after load. The last batch can now be dropped.
        File prior=bank;
        bank=dir;
        if(prior!=null)org.telegram.messenger.Utilities.globalQueue.postRunnable(()->deleteBank(prior));
        // All base cues first, optional variants must not delay basic audio.
        for(CvsSoundCue cue:cues){
            int base=cue.ordinal()*STRIDE;
            sampleGain[base]=1f;
            externalSample[base]=false;
            loadSample(file(dir,cue),base,cue.priority);
        }
        for(CvsSoundCue cue:cues) {
            int i=cue.ordinal()*STRIDE;
            for(int v=0;v<VARIANTS;v++){
                int slot=i+1+v;
                sampleGain[slot]=gains[slot];
                externalSample[slot]=externalFlags[slot];
                loadSample(cue.resourceChime()?resourceVariant(dir,cue,v):new File(dir,variantName(cue,v)),slot,cue.priority);
            }
        }
    }
    private void loadSample(File sample,int index,int priority) {
        if(!sample.isFile())return;
        try(FileInputStream in=new FileInputStream(sample)) {
            samples[index]=pool.load(in.getFD(),0,sample.length(),1);
            if(samples[index]!=0)decoding++;else{loadErrors++;effectsError="load returned 0: "+sample.getName();}
        } catch(IOException | RuntimeException error) {
            samples[index]=0;loadErrors++;effectsError=error.getClass().getSimpleName()+": "+sample.getName();
        }
    }
    private int chooseSample(int cueIndex) {
        int base=cueIndex*STRIDE;
        for(int offset=0;offset<VARIANTS;offset++) {
            int v=(nextVariant[cueIndex]+offset)%VARIANTS;
            if(loaded[base+1+v]) {
                nextVariant[cueIndex]=(v+1)%VARIANTS;
                return base+1+v;
            }
        }
        return loaded[base]?base:-1;
    }

    private boolean resultMode;
    void setResultMode(boolean value){
        if(resultMode==value)return;
        resultMode=value;
        music.setAllowed(focused&&requested&&!resultMode);
        syncAmbience();
    }
    void setEffectsAllowed(boolean allowed){
        if(effectsAllowed&&!allowed)stopStreams();
        effectsAllowed=allowed;
        syncAmbience();
    }
    void setAmbienceScene(boolean value){ambience.setScene(value);}
    private void syncAmbience(){
        ambience.setAllowed(!closed&&requested&&focused&&effectsAllowed&&!resultMode);
    }
    void setRunning(boolean running) {
        if(closed || requested==running)return;
        requested=running;
        main.removeCallbacks(retryFocus);
        if(!running){
            focused=false;music.setAllowed(false);syncAmbience();stopStreams();abandonFocus();return;
        }
        resetGates();focusRetries=0;requestFocus();syncAmbience();
    }
    private void requestFocus(){
        if(closed||!requested||focusHeld||manager==null||(volume<=0&&musicVolume<=0&&ambienceVolume<=0))return;
        try{
            int result;
            if(android.os.Build.VERSION.SDK_INT>=26){
                if(focusRequest==null)focusRequest=new android.media.AudioFocusRequest.Builder(
                        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        .setOnAudioFocusChangeListener(focusListener,main).build();
                result=manager.requestAudioFocus(focusRequest);
            }else result=manager.requestAudioFocus(focusListener,AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);
            focusHeld=result==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
            focused=focusHeld;
            music.setAllowed(focused&&!resultMode);
            if(!focused)android.util.Log.w("OriGramPvSMusic","Game audio focus not granted: "+result);
        }catch(RuntimeException error){
            focused=false;focusHeld=false;music.setAllowed(false);
            android.util.Log.w("OriGramPvSMusic","Audio focus request failed",error);
        }
        syncAmbience();
        main.removeCallbacks(retryFocus);
        if(!focusHeld&&++focusRetries<=4)main.postDelayed(retryFocus,750);
    }
    void retryMusic(){
        if(closed)return;
        music.retry();
        if(requested&&!focusHeld){focusRetries=0;requestFocus();}
    }
    void retryFocusIfNeeded(){
        if(requested&&!focusHeld&&!closed){focusRetries=0;requestFocus();}
    }
    String musicDiagnostics(){
        int system=-1,max=-1;
        if(manager!=null)try{
            system=manager.getStreamVolume(AudioManager.STREAM_MUSIC);
            max=manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        }catch(RuntimeException ignored){}
        return music.diagnostics()+"\nFocus="+focused+" · requested="+requested
                +"\nSystem media "+system+"/"+max
                +"\n"+effectsDiagnostics()+"\n"+ambience.diagnostics();
    }

    private String effectsDiagnostics(){
        int ready=0,total=0,external=0;
        for(int i=0;i<samples.length;i++){
            if(loaded[i]){ready++;if(externalSample[i])external++;}
            if(samples[i]!=0)total++;
        }
        return "SFX "+Math.round(volume*100)+"% · "+(preparingBank?"PREPARING":pool==null?"NO_POOL":"READY "+ready+"/"+total)
                +" · external="+external+" · battle="+effectsAllowed+" · played="+played+" · errors="+loadErrors+"/"+playErrors
                +(effectsError.isEmpty()?"":"\nSFX: "+effectsError);
    }
    void retryEffects(){
        if(closed||preparingBank)return;
        stopStreams();
        if(pool!=null){pool.setOnLoadCompleteListener(null);pool.release();pool=null;}
        deleteBank(bank);bank=null;
        java.util.Arrays.fill(samples,0);java.util.Arrays.fill(loaded,false);
        java.util.Arrays.fill(externalSample,false);
        java.util.Arrays.fill(nextVariant,0);
        decoding=loadErrors=playErrors=played=0;effectsError="";resetGates();
        startBank();
    }
    // Explicit preview is allowed in the settings dialog (battle itself is paused).
    void previewEffects(){
        if(closed)return;
        if(!tryPlay(CvsSoundCue.COLLECT,true)){
            if(volume<=0||!focused||preparingBank)return;
            if(chooseSample(CvsSoundCue.COLLECT.ordinal())<0)retryEffects();
        }
    }

    private void onFocus(int change) {
        if(closed || !requested || !focusHeld)return;
        if(change==AudioManager.AUDIOFOCUS_GAIN) {
            focused=true;resetGates();music.setAllowed(!resultMode);
        } else {
            focused=false;music.setAllowed(false);stopStreams();
            if(change==AudioManager.AUDIOFOCUS_LOSS) abandonFocus();
        }
        syncAmbience();
    }
    private void abandonFocus() {
        if(focusHeld && manager!=null) {
            focusHeld=false;
            try {
                if(android.os.Build.VERSION.SDK_INT>=26 && focusRequest!=null)
                    manager.abandonAudioFocusRequest(focusRequest);
                else manager.abandonAudioFocus(focusListener);
            } catch(RuntimeException ignored) {}
        }
    }

    void raidScore(int pressure){if(!closed)music.adapt(CvsMusic.Track.BATTLE,pressure);}
    void preview(org.telegram.messenger.OriGramMusicCatalog.Song song){music.preview(song);}
    void score(CvsBattleModel battle,CvsMusic.Track theme){music.adapt(battle.boss.active?CvsMusic.Track.BOSS:theme,CvsScore.pressure(battle));}
    void selectMusic(CvsMusic.Track track) { if(!closed)music.select(track); }

    void setVolume(float value) {
        volume=CvsSkeleton.clamp01(value);
        if(volume==0)stopStreams();
        else if(battleCues!=null&&!preparingBank&&pool!=null&&!closed&&!prepared.containsAll(battleCues))prepareMissing();
        refreshVolumeFocus();
    }
    void setMusicLeveling(boolean value){if(!closed)music.setLeveling(value);}
    void setMusicVolume(float value) {
        musicVolume=CvsSkeleton.clamp01(value);
        music.setVolume(musicVolume);
        refreshVolumeFocus();
    }
    void setAmbienceVolume(float value){
        ambienceVolume=CvsSkeleton.clamp01(value);
        ambience.setVolume(ambienceVolume);
        refreshVolumeFocus();
    }
    private void refreshVolumeFocus() {
        if(closed)return;
        if(volume==0 && musicVolume==0 && ambienceVolume==0) {
            focused=false;music.setAllowed(false);syncAmbience();abandonFocus();
        } else if(requested && !focusHeld) {
            focusRetries=0;requestFocus();
        }
    }

    void play(CvsSoundCue cue) { tryPlay(cue); }
    void play(CvsSoundCue cue,float pan){tryPlay(cue,false,pan);}

    void playEvents(CvsSoundEvents events){
        long mask=events.drain();
        playLane(mask&RESOURCE_MASK,events);
        playLane(mask&~RESOURCE_MASK,events);
    }
    void playBatch(long mask) {
        playLane(mask&RESOURCE_MASK,null);
        playLane(mask&~RESOURCE_MASK,null);
    }
    private void playLane(long mask,CvsSoundEvents events){
        while(mask!=0) {
            CvsSoundCue cue=CvsSoundEvents.highest(mask,cueCursor);
            if(cue==null) return;
            if(tryPlay(cue,false,events==null?0:events.pan(cue))) {
                cueCursor=(cue.ordinal()+1)%CUES.length;
                return;
            }
            mask &= ~CvsSoundEvents.bit(cue);
        }
    }

    private boolean tryPlay(CvsSoundCue cue) {return tryPlay(cue,false);}
    private boolean tryPlay(CvsSoundCue cue,boolean preview){return tryPlay(cue,preview,0);}
    private boolean tryPlay(CvsSoundCue cue,boolean preview,float pan) {
        int i=cue.ordinal();
        if(closed || !requested || (!preview&&!effectsAllowed) || !focused || pool==null || volume<=0)return false;
        int sample=chooseSample(i);
        if(sample<0 || !(cue.resourceEvent()?resourceGate:gate).allow(cue,SystemClock.elapsedRealtime()))return false;
        try {
            // Keep variations subtle, without changing simulation timing.
            boolean recorded=sample%STRIDE!=0 && !cue.resourceChime();
            float rate=cue.resourceChime()?1f:recorded?.94f+.12f*variation.nextFloat():.97f+.06f*variation.nextFloat();
            float gain=volume*cue.playbackGain()*(recorded?.96f+.04f*variation.nextFloat():1f);
            if(cue.spawn())gain*=.62f;
            if(cue==CvsSoundCue.WIFI_COLLECT)gain*=.50f;
            else if(cue==CvsSoundCue.BATTERY||cue==CvsSoundCue.EYE)gain*=.78f;
            float calibrated=Math.min(1,gain*sampleGain[sample]);
            float left=CvsSoundEvents.left(pan),right=CvsSoundEvents.right(pan);
            int id=pool.play(samples[sample],calibrated*left,calibrated*right,cue.priority,0,rate);
            int base=i*STRIDE;
            if(id==0&&sample!=base&&loaded[base])
                id=pool.play(samples[base],gain*left,gain*right,cue.priority,0,1f);
            if(id!=0) {
                played++;
                int slot=streamCursor;
                streamCursor=(streamCursor+1)%streams.length;
                // Keep every tracked live stream stoppable on pause. Older
                // handles may already be finished; stopping them is harmless.
                if(streams[slot]!=0)pool.stop(streams[slot]);
                streams[slot]=id;
                return true;
            }
            playErrors++;effectsError="play returned 0: "+cue.name();
        } catch(RuntimeException error) {playErrors++;effectsError=error.getClass().getSimpleName();}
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
        main.removeCallbacks(retryFocus);
        music.close();ambience.close();stopStreams();abandonFocus();
        if(pool!=null) {
            pool.setOnLoadCompleteListener(null);
            pool.release();pool=null;
        }
        deleteBank(bank);bank=null;
        // An in-flight worker checks closed and cleans up its own directory.
    }
}
