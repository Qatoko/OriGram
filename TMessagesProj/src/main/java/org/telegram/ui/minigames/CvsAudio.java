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
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Random;

/** All SoundPool/focus calls on the main thread. Installed OGG files are
 * loaded directly; only original fallback WAVs are generated off the UI thread.
 * No pending playback is queued while paused, loading or without audio focus. */
final class CvsAudio {
    private static final int MAX_STREAMS=6;
    private static final CvsSoundCue[] CUES=CvsSoundCue.values();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final AudioManager manager;
    private final CvsMusic music;
    private final CvsGuideAudio guideAudio;
    private float musicVolume=CvsAudioBalance.DEFAULT_MUSIC/100f;
    private final CvsSoundGate gate=new CvsSoundGate();
    private final CvsSoundGate resourceGate=new CvsSoundGate();
    private final CvsSoundGate contactGate=new CvsSoundGate();
    private final CvsMixDynamics mix=new CvsMixDynamics();
    private static final long RESOURCE_MASK=resourceMask();
    private static long resourceMask(){
        long mask=0;
        for(CvsSoundCue cue:CUES)if(cue.resourceEvent())mask|=CvsSoundEvents.bit(cue);
        return mask;
    }
    private static final long CONTACT_MASK=contactMask();
    private static long contactMask(){long mask=0;for(CvsSoundCue cue:CUES)if(cue.contact())mask|=CvsSoundEvents.bit(cue);return mask;}
    private void resetGates(){gate.reset();resourceGate.reset();contactGate.reset();}
    private static final int VARIANTS=3, STRIDE=VARIANTS+1, MAX_ASSET_BYTES=256*1024;
    private final int[] samples=new int[CUES.length*STRIDE];
    private final boolean[] loaded=new boolean[samples.length];
    private final float[] sampleGain=new float[samples.length];
    private final boolean[] externalSample=new boolean[samples.length];
    private final int[] nextVariant=new int[CUES.length];
    private final Random variation=new Random();
    // Three admission lanes and longer recorded effects may overlap. SoundPool
    // independently caps actual concurrent playback at six.
    private final int[] streams=new int[128];
    private int streamCursor, cueCursor;
    private long nextLayer;
    private SoundPool pool;
    private final Context app;
    private volatile int bankGeneration;
    private int loadErrors, playErrors, played;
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
        new Thread(()->prepare(cache,generation,cues),"CvS-audio-bank").start();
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
        guideAudio=new CvsGuideAudio(app);guideAudio.setVolume(volume);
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
            prepareAsync(prepared.isEmpty()?java.util.EnumSet.of(CvsSoundCue.SELECT,CvsSoundCue.COLLECT,
                    CvsSoundCue.PREMIUM_STRIKE,CvsSoundCue.STICKER_LAND,CvsSoundCue.STICKER_THROW):prepared.clone(),generation);
        } catch(RuntimeException error) {
            if(pool!=null) pool.release();
            pool=null;preparingBank=false;effectsError=error.getClass().getSimpleName();
        }
    }

    private boolean stale(int generation){return closed||generation!=bankGeneration;}
    private void prepare(File cache,int generation,java.util.EnumSet<CvsSoundCue> cues) {
        File dir=null;
        boolean handedOff=false;
        try {
            dir=File.createTempFile("cvs-audio-",".tmp",cache);
            if(!dir.delete() || !dir.mkdir()) return;
            File[] sources=new File[samples.length];
            float[] gains=new float[samples.length];
            java.util.Arrays.fill(gains,1f);
            boolean[] externalFlags=new boolean[samples.length];
            File externalRoot=org.telegram.messenger.OriGramPvSPacks.directory(app,org.telegram.messenger.OriGramPvSPacks.Pack.EFFECTS);
            for(CvsSoundCue cue:cues) {
                if(stale(generation))return;
                int index=cue.ordinal()*STRIDE;
                File fallback=file(dir,cue);
                try(FileOutputStream out=new FileOutputStream(fallback)){
                    CvsSoundSynth.write(cue,out);
                }
                sources[index]=fallback;
                // The resource chimes are intentionally original synthesized notes.
                if(cue.resourceChime()&&cue!=CvsSoundCue.WIFI_COLLECT){
                    for(int v=0;v<VARIANTS;v++){
                        if(stale(generation))return;
                        File variant=resourceVariant(dir,cue,v);
                        try(FileOutputStream out=new FileOutputStream(variant)){
                            CvsSoundSynth.write(cue,out,v+1);
                        }
                        sources[index+1+v]=variant;
                    }
                    continue;
                }
                if(externalRoot==null)continue;
                if(cue.materialVariants()){
                    for(int v=0;v<VARIANTS;v++){
                        int slot=index+1+v;
                        sources[slot]=materialVariant(externalRoot,cue,v);
                        externalFlags[slot]=sources[slot]!=null;
                        gains[slot]=CvsAudioBalance.groupedGain(cue,v);
                    }
                    continue;
                }
                java.util.List<CvsRecordedAudio.Sample> curated=CvsRecordedAudio.variants(externalRoot,cue);
                java.util.List<File> external=curated.isEmpty()?externalVariants(externalRoot,cue):java.util.Collections.emptyList();
                for(int v=0;v<VARIANTS;v++){
                    if(stale(generation))return;
                    int slot=index+1+v;
                    if(v<curated.size()){
                        CvsRecordedAudio.Sample sample=curated.get(v);
                        sources[slot]=sample.file;gains[slot]=sample.gain;
                    }else if(v<external.size()){
                        sources[slot]=external.get(v);
                        gains[slot]=CvsAudioBalance.groupedGain(cue,v);
                    }
                    externalFlags[slot]=sources[slot]!=null;
                }
            }
            if(stale(generation))return;
            final File ready=dir;
            handedOff=main.post(() -> {
                if(closed||generation!=bankGeneration){deleteBank(ready);return;}
                load(ready,cues,sources,gains,externalFlags);preparingBank=false;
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
    private static File materialVariant(File root,CvsSoundCue cue,int tier){
        String group=cue==CvsSoundCue.IMPACT?
                (tier==0?"bot_hit_light":tier==1?"bot_hit_medium":"bot_hit_heavy"):
                (tier==2?"fighter_hit_heavy":"fighter_hit_light");
        File[] list=new File(root,"sfx/"+group).listFiles(f->f.isFile()&&f.getName().endsWith(".ogg")
                &&f.length()>0&&f.length()<=MAX_ASSET_BYTES);
        return list==null||list.length==0?null:list[java.util.concurrent.ThreadLocalRandom.current().nextInt(list.length)];
    }
    private java.util.List<File> externalVariants(File root,CvsSoundCue cue){
        if(cue.spawn()||cue==CvsSoundCue.BOSS)return CvsSpawnAudio.variants(root,cue);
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
    private static void deleteBank(File dir) {
        if(dir==null)return;
        if(dir.isDirectory()) {
            File[] files=dir.listFiles();
            if(files!=null) for(File f:files) f.delete();
        }
        dir.delete();
    }
    private void load(File dir,java.util.EnumSet<CvsSoundCue> cues,File[] sources,float[] gains,boolean[] externalFlags) {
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
            loadSample(sources[base],base,cue.priority);
        }
        for(CvsSoundCue cue:cues) {
            int i=cue.ordinal()*STRIDE;
            for(int v=0;v<VARIANTS;v++){
                int slot=i+1+v;
                sampleGain[slot]=gains[slot];
                externalSample[slot]=externalFlags[slot];
                loadSample(sources[slot],slot,cue.priority);
            }
        }
    }
    private void loadSample(File sample,int index,int priority) {
        if(sample==null||!sample.isFile())return;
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
    }
    void setEffectsAllowed(boolean allowed){
        if(effectsAllowed&&!allowed)stopStreams();
        effectsAllowed=allowed;
    }
    void setBattleScene(boolean value){
        if(!value)mix.reset();
    }
    void setRunning(boolean running) {
        if(closed || requested==running)return;
        requested=running;
        main.removeCallbacks(retryFocus);
        if(!running){
            focused=false;music.setAllowed(false);stopStreams();abandonFocus();return;
        }
        resetGates();focusRetries=0;requestFocus();
    }
    private void requestFocus(){
        if(closed||!requested||focusHeld||manager==null||(volume<=0&&musicVolume<=0))return;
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
                +"\n"+effectsDiagnostics();
    }

    private String effectsDiagnostics(){
        int ready=0,total=0,external=0;
        for(int i=0;i<samples.length;i++){
            if(loaded[i]){ready++;if(externalSample[i])external++;}
            if(samples[i]!=0)total++;
        }
        return "SFX "+Math.round(volume*100)+"% · "+(preparingBank?"PREPARING":pool==null?"NO_POOL":"READY "+ready+"/"+total)
                +" · external="+external+" · battle="+effectsAllowed+" · played="+played+" · errors="+loadErrors+"/"+playErrors
                +" · density="+Math.round(mix.pressure(SystemClock.elapsedRealtime())*10)/10f
                +(effectsError.isEmpty()?"":"\nSFX: "+effectsError);
    }
    void retryEffects(){
        if(closed)return;
        // A newly installed pack must replace even a bank currently preparing.
        // Old worker callbacks and partial files are isolated by generation.
        bankGeneration++;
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

    void battleScore(int pressure){if(!closed)music.adapt(CvsMusic.Track.BATTLE,pressure);}
    void preview(org.telegram.messenger.OriGramMusicCatalog.Song song){music.preview(song);}

    void selectMusic(CvsMusic.Track track) { if(!closed)music.select(track); }

    void setVolume(float value) {
        volume=CvsSkeleton.clamp01(value);
        guideAudio.setVolume(volume);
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
    private void refreshVolumeFocus() {
        if(closed)return;
        if(volume==0 && musicVolume==0) {
            focused=false;music.setAllowed(false);abandonFocus();
        } else if(requested && !focusHeld) {
            focusRetries=0;requestFocus();
        }
    }

    boolean noteGuide(Object owner,CvsCampaign mentor,int vowel,float rate){
        return !closed&&requested&&focused&&effectsAllowed&&volume>0&&guideAudio.note(owner,mentor,vowel,rate);
    }
    boolean reactGuide(Object owner,CvsCampaign mentor,CvsGuideView.Pose pose,String phrase,int durationMs){
        return !closed&&requested&&focused&&effectsAllowed&&volume>0&&guideAudio.react(owner,mentor,pose,phrase,durationMs);
    }
    void stopGuide(Object owner){guideAudio.stop(owner);}
    void stopGuide(){guideAudio.stop();}
    void play(CvsSoundCue cue) { tryPlay(cue); }
    void play(CvsSoundCue cue,float pan){tryPlay(cue,false,pan);}
    /** Quiet material feedback from already authenticated recordings.
     * Never substitute combat synthesis for an unavailable object recording. */
    void playWorldObject(FvsWorldProps.Kind kind,float worldX){
        float pan=CvsSoundEvents.clampPan(2*worldX/1000f-1);
        CvsSoundCue cue;
        switch(kind){
            case BIN:case CHIME:cue=CvsSoundCue.PREMIUM_STRIKE;break;
            case BENCH:case CRATE:cue=CvsSoundCue.STICKER_LAND;break;
            case BOOK:cue=CvsSoundCue.STICKER_THROW;break;
            default:play(CvsSoundCue.SELECT,pan);return;
        }
        if(closed||!requested||!effectsAllowed||!focused||pool==null||volume<=0)return;
        int sample=chooseSample(cue.ordinal());
        if(sample<0||!externalSample[sample]){
            play(CvsSoundCue.SELECT,pan);return;
        }
        long now=SystemClock.elapsedRealtime();
        if(!gate.allow(cue,now))return;
        try{
            float gain=Math.min(1,volume*CvsAudioBalance.EFFECTS_BUS*.42f*sampleGain[sample]);
            int id=pool.play(samples[sample],gain*CvsSoundEvents.left(pan),gain*CvsSoundEvents.right(pan),
                    1,0,.98f+.04f*variation.nextFloat());
            if(id!=0){rememberStream(id);played++;}
        }catch(RuntimeException error){playErrors++;effectsError=error.getClass().getSimpleName();}
    }

    void playEvents(CvsSoundEvents events){
        long mask=events.drain();
        observeMix(mask,events);
        playLane(mask&RESOURCE_MASK,events);
        playLane(mask&CONTACT_MASK,events);
        playLane(withoutCrowdedAttacks(mask),events);
    }
    void playBatch(long mask) {
        observeMix(mask,null);
        playLane(mask&RESOURCE_MASK,null);
        playLane(mask&CONTACT_MASK,null);
        playLane(withoutCrowdedAttacks(mask),null);
    }
    private long withoutCrowdedAttacks(long mask){
        long other=mask&~(RESOURCE_MASK|CONTACT_MASK);
        if((mask&CONTACT_MASK)==0)return other;
        float density=mix.pressure(SystemClock.elapsedRealtime());
        long pending=other;
        while(pending!=0){int i=Long.numberOfTrailingZeros(pending);long bit=1L<<i;
            if(CvsMixDynamics.skipRoutine(CUES[i],density,true))other&=~bit;
            pending&=pending-1;
        }
        return other;
    }
    private void observeMix(long mask,CvsSoundEvents events){
        if(mask==0||closed||!requested||!effectsAllowed||!focused||volume<=0)return;
        float weight=0;
        // Count actual coalesced events, not just distinct sound types.
        // Bit 63 is valid: iterate until zero, not while mask is positive.
        while(mask!=0&&weight<6){
            int index=Long.numberOfTrailingZeros(mask);
            CvsSoundCue cue=CUES[index];
            weight+=CvsMixDynamics.weight(cue)*(events==null?1:Math.min(6,events.count(cue)));
            mask&=mask-1;
        }
        if(weight>0)mix.observe(weight,SystemClock.elapsedRealtime());
    }
    private void playLane(long mask,CvsSoundEvents events){
        while(mask!=0) {
            CvsSoundCue cue=CvsSoundEvents.highest(mask,cueCursor);
            if(cue==null) return;
            if(tryPlay(cue,false,events==null?0:events.pan(cue),events==null?.5f:events.strength(cue))) {
                cueCursor=(cue.ordinal()+1)%CUES.length;
                return;
            }
            mask &= ~CvsSoundEvents.bit(cue);
        }
    }

    private boolean tryPlay(CvsSoundCue cue) {return tryPlay(cue,false);}
    private boolean tryPlay(CvsSoundCue cue,boolean preview){return tryPlay(cue,preview,0);}
    private boolean tryPlay(CvsSoundCue cue,boolean preview,float pan){return tryPlay(cue,preview,pan,.5f);}
    private boolean tryPlay(CvsSoundCue cue,boolean preview,float pan,float strength) {
        int i=cue.ordinal();
        if(closed || !requested || (!preview&&!effectsAllowed) || !focused || pool==null || volume<=0)return false;
        int sample=chooseSample(i);
        if(cue.materialVariants()){
            int preferred=i*STRIDE+1+CvsImpactAudio.tier(strength);
            if(loaded[preferred])sample=preferred;
            else if(loaded[i*STRIDE])sample=i*STRIDE; // Never use a heavy record for a missing light tier.
        }
        long now=SystemClock.elapsedRealtime();
        if(sample<0 || !(cue.resourceEvent()?resourceGate:cue.contact()?contactGate:gate).allow(cue,now))return false;
        try {
            int base=i*STRIDE;
            boolean recorded=externalSample[sample];
            float density=preview?0:mix.pressure(now);
            boolean layered=!preview&&CvsMixDynamics.allowLayer(cue,density)
                    &&CvsSoundLayers.allow(cue,now,nextLayer,recorded,loaded[base]);
            // Wi-Fi's recorded sample is a mechanism, not the credit cue.
            // Keep the entire synthesized credit as the main voice.
            int mainSample=(cue==CvsSoundCue.WIFI_COLLECT||cue==CvsSoundCue.BOSS)&&loaded[base]?base:sample;
            int extra=mainSample==base?sample:base;
            layered=layered&&extra!=mainSample;
            float rate=cue.resourceChime()||cue==CvsSoundCue.BOSS?1f:recorded?.94f+.12f*variation.nextFloat():.97f+.06f*variation.nextFloat();
            float gain=volume*CvsAudioBalance.EFFECTS_BUS*cue.playbackGain()*(recorded?.96f+.04f*variation.nextFloat():1f)
                    *CvsMixDynamics.baseGain(cue)*CvsMixDynamics.gain(cue,density);
            int priority=CvsMixDynamics.priority(cue);
            if(cue.contact()){
                gain*=CvsImpactAudio.gain(strength);
                rate*=CvsImpactAudio.rate(strength);
            }
            if(cue.spawn())gain*=.62f;
            if(cue==CvsSoundCue.BOSS)gain*=.80f;
            if(cue==CvsSoundCue.WIFI_COLLECT)gain*=.64f;
            else if(cue==CvsSoundCue.BATTERY||cue==CvsSoundCue.EYE)gain*=.78f;
            float calibrated=Math.min(1,gain*sampleGain[mainSample]*CvsSoundLayers.mainGain(cue,layered));
            float left=CvsSoundEvents.left(pan),right=CvsSoundEvents.right(pan);
            int id=pool.play(samples[mainSample],calibrated*left,calibrated*right,priority,0,rate);
            if(id==0&&mainSample!=base&&loaded[base]){
                id=pool.play(samples[base],gain*left,gain*right,priority,0,cue.contact()?CvsImpactAudio.rate(strength):1f);
                layered=false;
            }
            if(id!=0){
                rememberStream(id);played++;
                if(layered&&!preview){
                    // One extra voice per interval, never at the expense of
                    // a higher-priority primary sound. Same spatial position.
                    nextLayer=now+CvsSoundLayers.MIN_GAP_MS;
                    float secondary=Math.min(1,gain*sampleGain[extra]*CvsSoundLayers.bodyGain(cue));
                    // An optional layer failing must not invalidate an
                    // already played main voice or cause another cue to play.
                    try{
                        int layer=pool.play(samples[extra],secondary*left,secondary*right,0,0,1f);
                        if(layer!=0)rememberStream(layer);
                    }catch(RuntimeException ignored){}
                }
                return true;
            }
            playErrors++;effectsError="play returned 0: "+cue.name();
        } catch(RuntimeException error) {playErrors++;effectsError=error.getClass().getSimpleName();}
        return false;
    }
    private void rememberStream(int id){
        int slot=streamCursor;
        streamCursor=(streamCursor+1)%streams.length;
        if(streams[slot]!=0&&streams[slot]!=id)pool.stop(streams[slot]);
        streams[slot]=id;
    }
    private void stopStreams() {
        guideAudio.stop();
        if(pool!=null) for(int id:streams) if(id!=0) {
            try { pool.stop(id); } catch(RuntimeException ignored) {}
        }
        java.util.Arrays.fill(streams,0);streamCursor=0;nextLayer=0;mix.reset();
    }
    void close() {
        if(closed)return;
        closed=true;requested=false;focused=false;
        main.removeCallbacks(retryFocus);
        music.close();stopStreams();guideAudio.close();abandonFocus();
        if(pool!=null) {
            pool.setOnLoadCompleteListener(null);
            pool.release();pool=null;
        }
        deleteBank(bank);bank=null;
        // An in-flight worker checks closed and cleans up its own directory.
    }
}
