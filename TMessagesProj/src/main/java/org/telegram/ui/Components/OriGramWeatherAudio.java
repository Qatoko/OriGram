package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.media.audiofx.Equalizer;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MediaController;

import java.util.ArrayList;
import java.util.Random;

/** Weather audio owned by one dedicated Looper. UI supplies snapshots and coalesced targets.
 * Missing optional assets fail quietly; effects never intercept gestures or request audio focus. */
public final class OriGramWeatherAudio {
    private static final String FIREWORKS = "weather_audio_fireworks";
    private static final String DIR = "origram/";
    private static final String RAIN = "weather_audio_rain", WATER = "weather_audio_water",
            SNOW = "weather_audio_snow", THUNDER = "weather_audio_thunder",
            LEAVES = "weather_audio_leaves", ICE = "weather_audio_ice", FOG = "weather_audio_fog", DUCK = "weather_audio_duck";
    private static final String[] NEAR = {"near_ori_01", "near_ori_02", "near_ori_03"};
    private static final String[] FAR = {"distant_ori_01", "distant_ori_02", "distant_ori_03", "distant_ori_04", "distant_ori_05"};
    private static final String[] SPLASH = {"water_splash_ori_01", "water_splash_ori_02"};
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());
    private static final class AudioThread {
        static final Handler handler;
        static {
            // Control/decoder work, not the real-time PCM output callback.
            HandlerThread thread=new HandlerThread("OriGramWeatherAudio",android.os.Process.THREAD_PRIORITY_DEFAULT);
            thread.start();
            handler=new Handler(thread.getLooper());
        }
    }
    private static Handler handler(){return AudioThread.handler;}
    private static void dispatch(Runnable task){
        Handler h=handler();
        if(Looper.myLooper()==h.getLooper())task.run();
        else h.post(task);
    }
    // All visual engine and View reads stay on the main thread.
    private static final class UiState {
        final boolean camera, recording, rain, water, liquid, snow, thunder, leaf, fog, frost, duck, fireworks;
        final float frostCoverage;
        UiState(boolean camera,boolean recording,boolean rain,boolean water,boolean liquid,
                boolean snow,boolean thunder,boolean leaf,boolean fog,boolean frost,boolean duck,boolean fireworks,float frostCoverage){
            this.camera=camera;this.recording=recording;this.rain=rain;this.water=water;this.liquid=liquid;
            this.snow=snow;this.thunder=thunder;this.leaf=leaf;this.fog=fog;this.frost=frost;this.duck=duck;this.fireworks=fireworks;
            this.frostCoverage=frostCoverage;
        }
    }
    private static volatile UiState ui=new UiState(false,false,false,false,false,false,false,false,false,false,false,false,0f);
    private static long lastUiSnapshot,lastUiWarm,lastUiThunder;
    private static boolean uiHostInactive;
    private static volatile boolean pollUi;
    private static final Runnable UI_POLL=new Runnable(){
        @Override public void run(){
            mainHandler.removeCallbacks(this);
            if(!pollUi)return;
            captureUi(true);
            if(pollUi)mainHandler.postDelayed(this,100L);
        }
    };
    private static void captureUi(boolean force){
        if(Looper.myLooper()!=Looper.getMainLooper())return;
        long now=SystemClock.uptimeMillis();
        if(!force&&now-lastUiSnapshot<100L)return;
        lastUiSnapshot=now;
        ui=new UiState(OriGramSnowEngine.cameraActive(),MediaController.getInstance().isRecordingAudio(),
                OriGramFloodEngine.getOption(0),OriGramFloodEngine.enabled(),OriGramFloodEngine.hasLiquidWater(),
                OriGramSnowEngine.capsEnabled()||OriGramSnowEngine.postsEnabled()||OriGramSnowEngine.messagesEnabled(),
                OriGramStormEngine.enabled(),OriGramLeafEngine.enabled(),OriGramFogEngine.enabled(),OriGramFrostEngine.enabled(),
                OriGramFloodEngine.getOption(7)&&OriGramFloodEngine.getWaterPercent()>=5,
                OriGramFireworksEngine.enabled(),OriGramFrostEngine.acousticCoverage());
    }
    private static void setUiPolling(boolean enabled){
        if(pollUi==enabled)return;
        pollUi=enabled;
        mainHandler.removeCallbacks(UI_POLL);
        if(enabled)mainHandler.post(UI_POLL);
    }
    // One mailbox per continuous input. Never queue one decoder command per
    // animation frame; preserve latest value and its real sampling time.
    private abstract static class Target {
        private float value;
        private long at;
        private boolean queued;
        private Ticket ticket=new Ticket();
        private final class Ticket implements Runnable {
            @Override public void run(){
                float v;long time;
                synchronized(Target.this){
                    if(ticket!=this||!queued)return;
                    queued=false;v=value;time=at;
                }
                apply(v,time);
            }
        }
        synchronized void offer(float v){
            if(isMuted()||getVolume()==0)return;
            value=v;at=SystemClock.uptimeMillis();
            if(!queued){queued=true;handler().post(ticket);}
        }
        synchronized void clear(){
            if(queued){
                handler().removeCallbacks(ticket);
                // A dequeued old runnable must not steal a newer target.
                ticket=new Ticket();
                queued=false;
            }
        }
        abstract void apply(float value,long at);
    }
    private static final Target DEPTH_INPUT=new Target(){
        void apply(float v,long at){applyWaterDepth(v,at);}
    }, RAIN_INPUT=new Target(){
        void apply(float v,long at){applyRain(v,at);}
    }, WATER_INPUT=new Target(){
        void apply(float v,long at){motion(waterMotion,v,at);}
    }, LEAF_INPUT=new Target(){
        void apply(float v,long at){motion(leafMotion,v,at);}
    }, FOG_INPUT=new Target(){
        void apply(float v,long at){motion(fogMotion,v,at);}
    }, FROST_INPUT=new Target(){
        void apply(float v,long at){motion(frostMotion,v,at);}
    };
    private static void clearTargets(){
        DEPTH_INPUT.clear();RAIN_INPUT.clear();WATER_INPUT.clear();LEAF_INPUT.clear();FOG_INPUT.clear();FROST_INPUT.clear();
    }
    private static final java.util.concurrent.atomic.AtomicInteger queuedEvents=new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.concurrent.atomic.AtomicInteger eventEpoch=new java.util.concurrent.atomic.AtomicInteger();
    private static void postEvent(Runnable event,long maxAge){
        if(isMuted()||getVolume()==0)return;
        if(queuedEvents.incrementAndGet()>32){queuedEvents.decrementAndGet();return;}
        captureUi(false);
        long at=SystemClock.uptimeMillis();
        int epoch=eventEpoch.get();
        dispatch(()->{
            try{
                if(epoch==eventEpoch.get()&&SystemClock.uptimeMillis()-at<=maxAge&&allowed()&&!hostInactive)event.run();
            }finally{queuedEvents.decrementAndGet();}
        });
    }
    private static final Random random = new Random();
    // Each event family owns a shuffled deck and one optional prewarmed clip.
    // The deck only advances when handed off to playback.
    private static final class VariantBag {
        final String[] files;
        final ArrayList<String> remaining = new ArrayList<>();
        String last;
        Clip warm;
        VariantBag(String[] files) { this.files = files; }
        VariantBag(String prefix, int count) {
            files = new String[count];
            for (int i = 0; i < count; i++) files[i] = prefix + (i + 1 < 10 ? "0" : "") + (i + 1);
        }
        String peek() {
            for (int i = remaining.size() - 1; i >= 0; i--)
                if (missing.contains(remaining.get(i))) remaining.remove(i);
            if (remaining.isEmpty()) {
                for (String file : files) if (!missing.contains(file)) remaining.add(file);
                java.util.Collections.shuffle(remaining, random);
                if (remaining.size() > 1 && remaining.get(0).equals(last))
                    java.util.Collections.swap(remaining, 0, 1 + random.nextInt(remaining.size() - 1));
            }
            return remaining.isEmpty() ? null : remaining.get(0);
        }
        void consume(String file) {
            remaining.remove(file);
            last = file;
        }
    }
    private static final VariantBag nearBag = new VariantBag(NEAR), farBag = new VariantBag(FAR),
            splashBag = new VariantBag(SPLASH),
            tapBag = new VariantBag("water_tap_ori_", 10),
            leafBag = new VariantBag("leaf_touch_ori_", 8),
            iceBag = new VariantBag("ice_crack_ori_", 10),
            snowBag = new VariantBag("snow_fall_ori_", 6),
            duckBag = new VariantBag("duck_squeak_ori_", 3),
            riseBag = new VariantBag("firework_rise_ori_", 2),
            bloomBag = new VariantBag("firework_bloom_ori_", 3);
    private static final ArrayList<Clip> active = new ArrayList<>();
    private static final java.util.HashSet<String> missing = new java.util.HashSet<>();
    private static final java.util.HashSet<String> rejectedLoopCache = new java.util.HashSet<>();
    private static final AudioAttributes attributes = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    private static Clip rain;
    private static boolean keepRainWarm;
    private static long rainRetryAt;
    private static final MotionLayer waterMotion = new MotionLayer("water_motion_ori", WATER);
    private static final MotionLayer leafMotion = new MotionLayer("leaf_motion_ori", LEAVES);
    private static final MotionLayer fogMotion = new MotionLayer("fog_motion_ori", FOG);
    private static final MotionLayer frostMotion = new MotionLayer("frost_motion_ori", ICE);
    private static final MotionLayer[] motionLayers = {waterMotion, leafMotion, fogMotion, frostMotion};
    private static boolean hasMotion() {
        for (MotionLayer layer : motionLayers) if (layer.clip != null) return true;
        return false;
    }
    private static final class MotionLayer {
        final String file, key;
        Clip clip;
        float target, gain;
        long updated, quietSince, retryAt;
        boolean keepWarm;
        MotionLayer(String file, String key) { this.file = file; this.key = key; }
    }
    private static MotionLayer motionLayer(Clip c) {
        for (MotionLayer layer : motionLayers) if (layer.file.equals(c.file)) return layer;
        return null;
    }
    private static boolean loopWanted(Clip c) {
        MotionLayer layer = motionLayer(c);
        return layer == null ? keepRainWarm || targetRain > 0f || rainGain > .001f
                : layer.keepWarm || layer.target > 0f || layer.gain > .001f;
    }
    private static float loopGain(Clip c) {
        MotionLayer layer = motionLayer(c);
        return layer == null ? rainGain : layer.gain;
    }
    private static final VariantBag[] variantBags = {tapBag, splashBag, iceBag, leafBag, snowBag, nearBag, farBag, duckBag, riseBag, bloomBag};
    private static final String[] variantKeys = {WATER, WATER, ICE, LEAVES, SNOW, THUNDER, THUNDER, DUCK, FIREWORKS, FIREWORKS};
    private static long lastWarmCheck, lastThunderWarm;
    private static int thunderGeneration;
    private static final int MAX_THUNDER_RETRIES = 2;
    private static final long PREPARE_TIMEOUT = 2500L, SAMPLE_TIMEOUT = 4000L, SAMPLE_RETRY = 1500L;
    private static final int MAX_TRANSIENT_PLAYERS = 12;
    private static SoundPool shortPool;
    private static final java.util.HashMap<String,Sample> samples=new java.util.HashMap<>();
    private static final ArrayList<ShortVoice> shortVoices=new ArrayList<>();
    private static final class Sample {
        int dry, wet;
        boolean dryReady, wetReady, failed;
        long requestedAt, retryAt;
    }
    private static final class ShortVoice {
        final int id; final String key,file; final float power,pan,baseRate;
        final int durationMs;
        long lastUpdate;
        float playedMs;
        float sentGain, sentRate;
        ShortVoice(int id,String key,String file,float power,float pan,float rate,long now,float gain,float actualRate){
            this.id=id;this.key=key;this.file=file;this.power=power;this.pan=pan;this.baseRate=rate;
            durationMs = OriGramWeatherAudioProfile.shortDuration(file);
            lastUpdate = now;
            sentGain=gain;sentRate=actualRate;
        }
        float position(long now) {
            return playedMs + Math.max(0L, now - lastUpdate) * sentRate;
        }
    }
    private static final String HAPTIC_THUNDER = "weather_haptic_thunder", HAPTIC_WATER = "weather_haptic_water", HAPTIC_SNOW = "weather_haptic_snow";
    private static final String UNDERWATER = "weather_audio_underwater";
    private static float targetRain, rainGain, targetDepth, audioDepth;
    // Private weather mix only: conservative overlap estimate, not a PCM limiter.
    private static float mixGain = 1f;
    private static final float MIX_HEADROOM = .90f;
    private static final float GAIN_EPSILON = .002f;
    private static long lastWater;
    private static long lastRain;
    // Keep silent prepared players only through a bounded host handoff.
    private static final long HOST_REUSE_MS=2200L;
    private static long hostReuseUntil;
    private static boolean tickPosted;
    private static volatile SharedPreferences settings;

    private OriGramWeatherAudio() {}
    private static SharedPreferences prefs() {
        if (settings == null) settings = ApplicationLoader.applicationContext.getSharedPreferences("origram_weather_audio", 0);
        return settings;
    }
    public static boolean defaultOption(String key) {
        switch (key) {
            case "weather_audio_underwater":
            case "weather_haptic_water":
            case "weather_haptic_leaves":
            case "weather_haptic_fog":
            case "weather_haptic_snow":
            case "weather_haptic_thunder":
            case "weather_haptic_ice":
                return true;
            default:
                return false;
        }
    }
    public static boolean getOption(String key) { return prefs().getBoolean(key, defaultOption(key)); }
    public static void setOption(String key, boolean value) {
        prefs().edit().putBoolean(key, value).apply();
        if(!value&&HAPTIC_THUNDER.equals(key))OriGramWeatherHaptics.cancelThunder();
        captureUi(true);
        dispatch(()->applyOption(key,value));
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    private static void applyOption(String key,boolean value){
        if (!value) {
            if (THUNDER.equals(key)) cancelThunderOnAudio(false);
            for (int i = 0; i < variantBags.length; i++) {
                if (variantKeys[i].equals(key)) release(variantBags[i].warm);
            }
            if (RAIN.equals(key)) {targetRain=0f;keepRainWarm=false;}
            for (MotionLayer layer : motionLayers) if (layer.key.equals(key)) {layer.target=0f;layer.keepWarm=false;}
            for (int i = active.size() - 1; i >= 0; i--) {
                Clip c = active.get(i);
                if (c.key.equals(key)) release(c);
            }
        }
        if(!value)updateShortVoices(SystemClock.uptimeMillis());
        if(!value && (rain!=null||hasMotion()))ensureTick();
        if (value) {
            lastWarmCheck = 0L;
            warmActiveEffectsOnAudio(SystemClock.uptimeMillis());
        }
    }
    public static int getVolume() {
        return Math.max(0,Math.min(200,prefs().getInt("volume",100)));
    }
    public static void setVolume(int value) {
        prefs().edit().putInt("volume",Math.max(0,Math.min(200,value))).apply();
        if(value<=0){pause();return;}
        captureUi(true);
        dispatch(OriGramWeatherAudio::applyVolume);
    }
    private static void applyVolume(){
        if(getVolume()==0){pauseOnAudio();return;}
        updateMix(SystemClock.uptimeMillis(), 0f, null, null, 0f, .5f);
        if (rain != null && rain.ready) gain(rain, rainGain);
        for (MotionLayer layer : motionLayers) if (layer.clip != null && layer.clip.ready) gain(layer.clip, layer.gain);
        for (Clip c : active) if (c.ready) gain(c, c.power);
        updateShortVoices(SystemClock.uptimeMillis());
    }
    public static boolean isMuted() { return prefs().getBoolean("muted", true); }
    /** Only the untouched initial mute may be lifted by enabling an effect.
     * An explicit mute is persisted and must be lifted by the master button. */
    public static void enableInitiallyMutedSound() {
        if (!prefs().contains("muted")) setMuted(false);
    }
    public static void setMuted(boolean muted) {
        if (isMuted() == muted) return;
        prefs().edit().putBoolean("muted", muted).apply();
        if (muted) {
            pause();
        } else {
            captureUi(true);
            dispatch(()->{lastWarmCheck=0L;warmActiveEffectsOnAudio(SystemClock.uptimeMillis());});
        }
        OriGramSnowEngine.invalidateWeatherHosts();
    }
    private static float clamp(float x) { return Math.max(0f, Math.min(1f, x)); }
    private static AudioManager audioManager;
    private static long lastModeCheck;
    private static boolean normalMode=true;
    private static boolean allowed() {
        if (ApplicationLoader.mainInterfacePaused || ui.camera || ui.recording || isMuted() || getVolume() == 0) return false;
        long now=SystemClock.uptimeMillis();
        if(lastModeCheck==0L||now-lastModeCheck>=80L){
            lastModeCheck=now;
            if(audioManager==null)audioManager=(AudioManager)ApplicationLoader.applicationContext.getSystemService(Context.AUDIO_SERVICE);
            normalMode=audioManager==null||audioManager.getMode()==AudioManager.MODE_NORMAL;
        }
        return normalMode;
    }
    private static final class Clip {
        final MediaPlayer player = new MediaPlayer();
        final String key;
        final String file;
        float power, pan, levelCorrection = -1f, motionCorrection = 1f;
        float sentLeft = -1f, sentRight = -1f;
        int durationMs;
        long startedAt, lastGainAt, lastHealthCheck, seekMs;
        int lastPosition = -1, stalledChecks;
        Runnable prepareWatchdog;
        boolean loopPauseArmed;
        boolean ready, released, warming, loopPlaying, cachedLoop;
        VariantBag thunderBag;
        int thunderAttempt, thunderToken;
        boolean skipEqualizer;
        long fadeEnd, fadeDuration;
        int sessionId, eqDepth = -1;
        Equalizer equalizer;
        boolean eqAttempted, eqEnabled;
        short[] bandCut;
        Clip(String file, String key, float power, float pan) { this.file = file; this.key = key; this.power = power; this.pan = clamp(pan); }
    }
    // Only the private weather players are filtered, never the system mix.
    // The audio tick interpolates the water depth before changing the private mix.
    public static void setWaterDepth(float depth) { DEPTH_INPUT.offer(depth); }
    private static void applyWaterDepth(float depth,long at) {
        targetDepth = clamp(depth);
        lastWater = at;
        if (rain == null && !hasMotion() && active.isEmpty()) audioDepth = combinedDepth(targetDepth);
    }

    private static float combinedDepth(float water) {
        if (!getOption(UNDERWATER)) return 0f;
        float frost = ui.frostCoverage;
        return 1f - (1f - clamp(water)) * (1f - .8f * frost);
    }

    private static float effectDepth(String key) {
        // The ice breaks at the surface. Only water can muffle its own crack.
        return ICE.equals(key) ? Math.min(audioDepth, targetDepth) : audioDepth;
    }

    private static void releaseEqualizer(Clip c) {
        if (c.equalizer != null) {
            try { c.equalizer.release(); } catch (RuntimeException ignored) {}
            c.equalizer = null;
        }
        c.eqEnabled = c.eqAttempted = false;
        c.eqDepth = -1;
        c.bandCut = null;
    }

    // Independent MediaPlayer sessions avoid device-specific shared-session
    // effect-chain conflicts when rain, sloshing and other loops overlap.
    private static void applyUnderwaterFilter(Clip c) {
        applyUnderwaterFilter(c, false);
    }
    private static void applyUnderwaterFilter(Clip c, boolean silentWarmup) {
        if (!c.ready || c.released || c.sessionId <= 0 || c.skipEqualizer) return;
        // Keep the effect chain stable from zero depth; only the band gains move.
        int steps = motionLayer(c) != null ? 50 : 20;
        int depth = Math.round(effectDepth(c.key) * steps);
        if (depth == c.eqDepth && !silentWarmup) return;
        c.eqDepth = depth;
        if (depth == 0 && !silentWarmup) {
            if (c.eqEnabled && c.equalizer != null && c.bandCut != null) {
                try { for (short i = 0; i < c.bandCut.length; i++) c.equalizer.setBandLevel(i, (short) 0); }
                catch (RuntimeException ignored) { releaseEqualizer(c); }
            }
            return;
        }
        try {
            if (!c.eqAttempted) {
                c.eqAttempted = true;
                c.equalizer = new Equalizer(0, c.sessionId);
                short bands = c.equalizer.getNumberOfBands();
                short min = c.equalizer.getBandLevelRange()[0];
                c.bandCut = new short[bands];
                for (short i = 0; i < bands; i++) {
                    float hz = c.equalizer.getCenterFreq(i) / 1000f;
                    float high = clamp((float) (Math.log(Math.max(250f, hz) / 250f) / Math.log(16f)));
                    c.bandCut[i] = (short) Math.max(min, -Math.round(1800f * high));
                }
            }
            if (c.equalizer == null || c.bandCut == null) return;
            for (short i = 0; i < c.bandCut.length; i++) {
                c.equalizer.setBandLevel(i, (short) Math.round(c.bandCut[i] * depth / (float) steps));
            }
            if (!c.eqEnabled) {
                if (c.equalizer.setEnabled(true) != 0) {
                    releaseEqualizer(c); c.eqAttempted = true; c.eqDepth = depth; return;
                }
                c.eqEnabled = true;
            }
        } catch (RuntimeException ignored) {
            releaseEqualizer(c);
            c.eqAttempted = true;
            c.eqDepth = depth;
        }
    }

    private static float nominalClipGain(Clip c,float power) {
        float attenuation=THUNDER.equals(c.key)?.26f:WATER.equals(c.key)?.18f:.45f;
        float headroom=RAIN.equals(c.key)?.85f:THUNDER.equals(c.key)?.82f:.52f;
        float normalization=c.levelCorrection>=0f?c.levelCorrection:OriGramWeatherAudioProfile.gain(c.file);
        return clamp(clamp(power)*normalization*c.motionCorrection*headroom
                *getVolume()/100f*(1f-attenuation*effectDepth(c.key)));
    }
    private static float panLeft(float pan){return (float)Math.cos(clamp(pan)*Math.PI*.5);}
    private static float panRight(float pan){return (float)Math.sin(clamp(pan)*Math.PI*.5);}

    // Add independent sounds by channel energy, using the current part of
    // each sample. A quiet echo shouldn't duck the next explosion or rain.
    private static float channelEnergy(float gain, float pan) {
        float channel = gain * pan;
        return channel * channel;
    }

    private static void updateMix(long now,float dt,String incomingFile,String incomingKey,float incomingPower,float incomingPan) {
        float left=0f,right=0f;
        if(rain!=null&&rain.ready&&!rain.released){
            float g = nominalClipGain(rain, rainGain) * OriGramWeatherAudioProfile.peakAt(rain.file, 0);
            left += channelEnergy(g, panLeft(rain.pan));
            right += channelEnergy(g, panRight(rain.pan));
        }
        for(MotionLayer layer:motionLayers){
            Clip c=layer.clip;
            if(c==null||!c.ready||c.released)continue;
            float g = nominalClipGain(c, layer.gain) * OriGramWeatherAudioProfile.peakAt(c.file, 0);
            left += channelEnergy(g, panLeft(c.pan));
            right += channelEnergy(g, panRight(c.pan));
        }
        for(Clip c:active){
            if(c.released||!c.ready||!getOption(c.key))continue;
            if(c.fadeEnd>0L&&now>=c.fadeEnd)continue;
            long elapsed = c.startedAt == 0L ? 0L : now - c.startedAt;
            float g = nominalClipGain(c, c.power) * OriGramWeatherAudioProfile.peakAt(c.file, elapsed + c.seekMs);
            left += channelEnergy(g, panLeft(c.pan));
            right += channelEnergy(g, panRight(c.pan));
        }
        for(ShortVoice v:shortVoices){
            float elapsed = v.position(now);
            if (elapsed >= v.durationMs || !getOption(v.key)) continue;
            float g = shortGain(v.key, v.file, v.power)
                    * OriGramWeatherAudioProfile.peakAt(v.file, (long) elapsed + OriGramWeatherAudioProfile.onset(v.file));
            left += channelEnergy(g, panLeft(v.pan));
            right += channelEnergy(g, panRight(v.pan));
        }
        if(incomingFile!=null){
            float g = shortGain(incomingKey, incomingFile, incomingPower)
                    * OriGramWeatherAudioProfile.peakAt(incomingFile, OriGramWeatherAudioProfile.onset(incomingFile));
            left += channelEnergy(g, panLeft(incomingPan));
            right += channelEnergy(g, panRight(incomingPan));
        }
        float target = Math.min(1f, MIX_HEADROOM / (float) Math.sqrt(Math.max(.0001f, Math.max(left, right))));
        if(target<mixGain)mixGain=target;
        else mixGain+=(target-mixGain)*(1f-(float)Math.exp(-dt*2.8f));
        if(Math.abs(target-mixGain)<.001f)mixGain=target;
    }
    private static void sendClipVolume(Clip c,float left,float right) {
        // Always send an exact mute, even when the last gain was very small.
        if(c.sentLeft>=0f&&c.sentRight>=0f
                &&(left!=0f||c.sentLeft==0f)&&(right!=0f||c.sentRight==0f)
                &&(left==0f||c.sentLeft!=0f)&&(right==0f||c.sentRight!=0f)
                &&Math.abs(left-c.sentLeft)<GAIN_EPSILON&&Math.abs(right-c.sentRight)<GAIN_EPSILON)return;
        c.player.setVolume(left,right);
        c.sentLeft=left;c.sentRight=right;
    }
    private static void gain(Clip c, float power) {
        if (c.released) return;
        float normalization = OriGramWeatherAudioProfile.gain(c.file);
        long now = SystemClock.uptimeMillis();
        float dt = c.lastGainAt == 0L ? .02f : Math.min(.25f, Math.max(0f,(now-c.lastGainAt)/1000f));
        c.lastGainAt = now;
        if(c.levelCorrection<0f) c.levelCorrection=normalization;
        else c.levelCorrection += (normalization-c.levelCorrection)*(1f-(float)Math.exp(-dt*5f));
        if(c.ready && c.startedAt!=0L && c.file.equals(waterMotion.file)) {
            try {
                float desired=OriGramWeatherAudioProfile.motionGain(c.file,c.player.getCurrentPosition());
                c.motionCorrection+=(desired-c.motionCorrection)*(1f-(float)Math.exp(-dt*3.2f));
            } catch(RuntimeException ignored) {}
        }
        float g = nominalClipGain(c,power) * mixGain;
        // Preserve the actual transient onset; soften only its ending.
        if (c.startedAt!=0L && motionLayer(c)==null && c!=rain && c.durationMs>0) {
            try {
                int remaining=c.durationMs-c.player.getCurrentPosition();
                float tail=Math.min(110f,Math.max(28f,c.durationMs*.13f));
                float t=clamp(remaining/tail);
                g*=t*t*(3f-2f*t);
            } catch(RuntimeException ignored) {}
        }
        // Both the bundled ambience and the PCM cache are crossfaded.
        // Fading to zero on every wrap creates a recurring dropout.
        if (c.fadeEnd > 0L) {
            float fade = clamp((c.fadeEnd - SystemClock.uptimeMillis()) / (float) Math.max(1L, c.fadeDuration));
            g *= fade * fade;
        }
        // Do not allocate an effect chain for a silent prewarmed player.
        // Some devices cannot allocate another effect chain while both water
        // and rain are playing. A retry can still play with depth attenuation.
        if (!c.skipEqualizer && (g > .0008f || c.eqEnabled)) applyUnderwaterFilter(c);
        try {
            // Constant-power stereo pan avoids a loudness jump at the center.
            sendClipVolume(c,g*panLeft(c.pan),g*panRight(c.pan));
        } catch (RuntimeException ignored) {}
    }
    private static void release(Clip c) {
        if (c == null || c.released) return;
        c.released = true;
        if (c.prepareWatchdog != null) {
            handler().removeCallbacks(c.prepareWatchdog);
            c.prepareWatchdog = null;
        }
        active.remove(c);
        for (VariantBag bag : variantBags) if (bag.warm == c) bag.warm = null;
        if (c == rain) { rain = null; rainGain = 0f; rainRetryAt=SystemClock.uptimeMillis()+750L; }
        for (MotionLayer layer : motionLayers) if (c == layer.clip) {
            layer.clip = null; layer.gain = 0f; layer.quietSince = 0L;
            layer.retryAt=SystemClock.uptimeMillis()+750L;
        }
        releaseEqualizer(c);
        try { c.player.release(); } catch (RuntimeException ignored) {}
    }
    private static Clip create(String file, String key, float power, float pan, boolean loop) {
        return create(file, key, power, pan, loop, false);
    }
    private static void startPrepared(Clip clip, boolean loop) {
        if (clip.released) return;
        if (!allowed() || !getOption(clip.key) || (loop && !loopWanted(clip))) { release(clip); return; }
        clip.ready = true;
        if (clip.prepareWatchdog != null) {
            handler().removeCallbacks(clip.prepareWatchdog);
            clip.prepareWatchdog = null;
        }
        if (clip.warming) return;
        if(loop){
            try { clip.durationMs = clip.player.getDuration(); } catch (RuntimeException ignored) {}
            if (clip == rain) {
                rainGain = 0f;
                if (targetRain > .0008f) startLoopMuted(clip);
            } else {
                MotionLayer layer = motionLayer(clip);
                if (layer != null) {
                    layer.gain = 0f;
                    if (layer.target > .015f) startLoopMuted(clip);
                } else syncLoop(clip,loopGain(clip));
            }
            ensureTick();return;
        }
        if (clip.fadeEnd > 0L && SystemClock.uptimeMillis() >= clip.fadeEnd) { release(clip); return; }
        updateMix(SystemClock.uptimeMillis(),0f,null,null,0f,.5f);
        gain(clip, loop ? loopGain(clip) : clip.power);
        try { clip.durationMs=clip.player.getDuration(); clip.player.start(); clip.startedAt=SystemClock.uptimeMillis(); }
        catch (RuntimeException e) { playbackFailed(clip); return; }
        if (DUCK.equals(clip.key) && android.os.Build.VERSION.SDK_INT >= 23) {
            try {
                clip.player.setPlaybackParams(clip.player.getPlaybackParams().setPitch(.94f+random.nextFloat()*.12f));
            } catch (RuntimeException ignored) {}
        }
    }
    private static Clip create(String file, String key, float power, float pan, boolean loop, boolean warming) {
        if (missing.contains(file)) return null;
        OriGramWeatherAudioProfile.request(file);
        Clip c = null;
        try (AssetFileDescriptor fd = ApplicationLoader.applicationContext.getAssets().openFd(DIR + file + ".ogg")) {
            java.io.File cached=loop&&!rejectedLoopCache.contains(file)
                    ?OriGramWeatherAudioProfile.loopFile(file,fd.getLength()):null;
            c = new Clip(file, key, power, pan);
            c.warming = warming;
            final Clip clip = c;
            c.player.setAudioAttributes(attributes);
            // Let Android allocate a distinct session for every player.
            c.sessionId = c.player.getAudioSessionId();
            if(cached!=null){
                c.cachedLoop=true;
                try(java.io.FileInputStream input=new java.io.FileInputStream(cached)){
                    c.player.setDataSource(input.getFD());
                }
            }else c.player.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            c.player.setLooping(loop);
            c.player.setOnPreparedListener(p -> {
                if (clip.released) return;
                clip.sessionId = p.getAudioSessionId();
                if (!allowed() || !getOption(clip.key) || (loop && !loopWanted(clip))) { release(clip); return; }
                long onset = loop ? 0L : OriGramWeatherAudioProfile.onset(clip.file);
                if (onset > 0L) {
                    try {
                        p.setOnSeekCompleteListener(player -> {
                            if (clip.released) return;
                            player.setOnSeekCompleteListener(null);
                            clip.seekMs = onset;
                            startPrepared(clip, loop);
                        });
                        if (android.os.Build.VERSION.SDK_INT >= 26) p.seekTo(onset, MediaPlayer.SEEK_CLOSEST);
                        else p.seekTo((int) onset);
                        return;
                    } catch (RuntimeException ignored) { p.setOnSeekCompleteListener(null); }
                }
                startPrepared(clip, loop);
            });
            c.player.setOnCompletionListener(p -> release(clip));
            c.player.setOnErrorListener((p, what, extra) -> { playbackFailed(clip); return true; });
            c.player.prepareAsync();
            // Includes both asynchronous preparation and the optional onset seek.
            // A missing callback must not occupy a warm slot or loop forever.
            c.prepareWatchdog = () -> {
                if (!clip.released && !clip.ready) playbackFailed(clip);
            };
            handler().postDelayed(c.prepareWatchdog, PREPARE_TIMEOUT);
            return c;
        } catch (Exception e) {
            // A broken/evicted PCM cache must not prevent the original loop.
            if(c!=null&&c.cachedLoop){
                rejectedLoopCache.add(file);
                release(c);
                return create(file,key,power,pan,loop,warming);
            }
            // Decoder/resource exhaustion is transient, not a missing asset.
            if (c == null && e instanceof java.io.IOException) missing.add(file);
            release(c);
            return null;
        }
    }
    private static boolean ensureShortPool(){
        if(shortPool!=null)return true;
        try{
            SoundPool pool=new SoundPool.Builder().setMaxStreams(64).setAudioAttributes(attributes).build();
            shortPool=pool;
            pool.setOnLoadCompleteListener((p,id,status)->handler().post(()->{
                if(p!=shortPool)return;
                for(Sample s:samples.values()){
                    if(s.dry==id){
                        s.dryReady=status==0;s.failed=status!=0;
                        if(s.failed)s.retryAt=SystemClock.uptimeMillis()+SAMPLE_RETRY;
                        break;
                    }
                    if(s.wet==id){s.wetReady=status==0;break;}
                }
            }));
            return true;
        }catch(RuntimeException e){shortPool=null;return false;}
    }
    private static void loadShort(String file){
        OriGramWeatherAudioProfile.request(file);
        if(!OriGramWeatherAudioProfile.ready(file))return;
        long now=SystemClock.uptimeMillis();
        Sample previous=samples.get(file);
        if(previous!=null){
            if(previous.dryReady)return;
            if(!previous.failed && now-previous.requestedAt>=SAMPLE_TIMEOUT){
                previous.failed=true;
                previous.retryAt=now+SAMPLE_RETRY;
            }
            if(!previous.failed||now<previous.retryAt)return;
            if(shortPool!=null){
                try{if(previous.dry!=0)shortPool.unload(previous.dry);}catch(RuntimeException ignored){}
                try{if(previous.wet!=0)shortPool.unload(previous.wet);}catch(RuntimeException ignored){}
            }
            samples.remove(file);
        }
        java.io.File dry=OriGramWeatherAudioProfile.shortFile(file,false);
        java.io.File wet=OriGramWeatherAudioProfile.shortFile(file,true);
        if(dry==null||!ensureShortPool())return;
        Sample sample=new Sample();sample.requestedAt=now;samples.put(file,sample);
        try{
            sample.dry=shortPool.load(dry.getAbsolutePath(),1);
            if(sample.dry==0)sample.failed=true;
        }catch(RuntimeException e){sample.failed=true;}
        if(sample.failed){sample.retryAt=now+SAMPLE_RETRY;return;}
        // Optional wet sample failure must not invalidate the dry recording.
        if(wet!=null){
            try{sample.wet=shortPool.load(wet.getAbsolutePath(),1);}catch(RuntimeException ignored){}
        }
    }
    private static float shortGain(String key,String file,float power){
        float attenuation=WATER.equals(key)?.18f:.45f;
        return clamp(clamp(power)*OriGramWeatherAudioProfile.gain(file)*.52f*getVolume()/100f*(1f-attenuation*effectDepth(key)));
    }
    private static float shortRate(String key, float base){
        return Math.max(.65f,Math.min(1.2f,base*(1f-.18f*effectDepth(key))));
    }
    private static boolean playShort(String file,String key,float power,float pan){
        Sample s=samples.get(file);
        if(s==null||!s.dryReady||s.failed||shortPool==null)return false;
        int id=effectDepth(key)>.42f&&s.wetReady?s.wet:s.dry;
        float base=DUCK.equals(key)?.94f+random.nextFloat()*.12f:1f;
        updateMix(SystemClock.uptimeMillis(),0f,file,key,power,pan);
        float rate=shortRate(key, base),g=shortGain(key,file,power)*mixGain;
        float angle=clamp(pan)*(float)(Math.PI*.5);
        try{
            // Under load, let a shell burst take precedence over a launch.
            int priority = file.startsWith("firework_bloom_") ? 2 : 1;
            int stream=shortPool.play(id,g*(float)Math.cos(angle),g*(float)Math.sin(angle),priority,0,rate);
            if(stream==0)return false;
            shortVoices.add(new ShortVoice(stream,key,file,power,pan,base,SystemClock.uptimeMillis(),g,rate));
            ensureTick();return true;
        }catch(RuntimeException e){return false;}
    }
    private static void updateShortVoices(long now){
        if(shortPool==null){shortVoices.clear();return;}
        for(int i=shortVoices.size()-1;i>=0;i--){
            ShortVoice s=shortVoices.get(i);
            // Keep a small grace period for stop/mute commands, outside the mix.
            if (s.position(now) >= s.durationMs + 100f) { shortVoices.remove(i); continue; }
            if(!getOption(s.key)){shortPool.stop(s.id);shortVoices.remove(i);continue;}
            float g=shortGain(s.key,s.file,s.power)*mixGain,a=clamp(s.pan)*(float)(Math.PI*.5);
            float rate=shortRate(s.key, s.baseRate);
            try{
                if(Math.abs(g-s.sentGain)>=GAIN_EPSILON||(g==0f)!=(s.sentGain==0f)){
                    shortPool.setVolume(s.id,g*(float)Math.cos(a),g*(float)Math.sin(a));
                    s.sentGain=g;
                }
                if(Math.abs(rate-s.sentRate)>=.005f){
                    shortPool.setRate(s.id,rate);
                    s.playedMs = s.position(now);
                    s.lastUpdate = now;
                    s.sentRate = rate;
                }
            }catch(RuntimeException ignored){}
        }
    }
    private static void releaseShortPool(){
        if(shortPool!=null){try{shortPool.release();}catch(RuntimeException ignored){}shortPool=null;}
        samples.clear();shortVoices.clear();
    }
    private static void playVariant(VariantBag bag, String key, float power, float pan) {
        if (!getOption(key) || !allowed()) return;
        String file = bag.peek();
        if (file == null) return;
        if (active.isEmpty() && rain == null && !hasMotion())
            audioDepth = combinedDepth(SystemClock.uptimeMillis() - lastWater <= 500L ? targetDepth : 0f);
        if(OriGramWeatherAudioProfile.isShort(file)){
            for(String candidate:bag.files)loadShort(candidate);
            // Prefer a ready shuffled variant during the initial preload. Do
            // not wait for a decoder if another recording can play immediately.
            if(!playShort(file,key,power,pan)){
                for(String candidate:bag.remaining){
                    if(!candidate.equals(file)&&playShort(candidate,key,power,pan)){file=candidate;bag.consume(file);return;}
                }
            }else{bag.consume(file);return;}
        }
        // A burst of gestures must not exhaust the decoders needed by ambience
        // and thunder. Prefer SoundPool above; keep existing audible tails.
        if (active.size() >= MAX_TRANSIENT_PLAYERS) return;
        Clip c = bag.warm;
        if (c != null && (!file.equals(c.file) || c.released)) {
            release(c);
            c = null;
        }
        if (c != null) {
            // Reuse even a still-preparing clip rather than opening the same
            // decoder twice. It starts as soon as its onset seek completes.
            bag.warm = null;
            c.warming = false;
            c.power = power;
            c.pan = clamp(pan);
            bag.consume(file);
            active.add(c);
            if (c.ready) startPrepared(c, false);
        } else {
            c = create(file, key, power, pan, false);
            if (c != null) {
                bag.consume(file);
                active.add(c);
            }
        }
        if (c != null) ensureTick();
        // Refill lazily; each category keeps at most one spare decoder.
        prepareNext(bag, key);
    }
    public static void tap(float pan, float force) {
        if (getOption(HAPTIC_WATER)) OriGramWeatherHaptics.waterTouch(force, false);
        if (!getOption(WATER)) return;
        postEvent(()->playVariant(tapBag, WATER, .25f + clamp(force) * .35f, pan),300L);
    }
    public static void drag(float pan, float force) {
        if (getOption(HAPTIC_WATER)) OriGramWeatherHaptics.waterTouch(force, true);
        if (!getOption(WATER)) return;
        // Gesture spacing is handled by the flood engine, not by the audio mixer.
        postEvent(()->playVariant(tapBag, WATER, .16f + .24f * clamp(force), pan),300L);
    }
    public static void splash(float force, float pan) {
        if (getOption(HAPTIC_WATER)) OriGramWeatherHaptics.splash(force);
        if (!getOption(WATER)) return;
        postEvent(()->playVariant(splashBag, WATER, .25f + .55f * clamp(force), pan),300L);
    }
    public static void drainSplash(float force, float pan, long durationMs) {
        if (getOption(HAPTIC_WATER)) OriGramWeatherHaptics.splash(force);
        if (!getOption(WATER)) return;
        // A drain animation ending must not cut off the natural splash tail.
        postEvent(()->playVariant(splashBag, WATER, .25f + .55f * clamp(force), pan),300L);
    }
    // Prepare once while the effect is available, but leave the decoder
    // paused at silence. Resuming the prepared player keeps the loop phase.
    private static void startLoopMuted(Clip clip) {
        if (clip == null || clip.released || !clip.ready || clip.loopPlaying) return;
        try {
            sendClipVolume(clip,0f,0f);
            // Allocate the filter at silence, not at the first audible depth step.
            if (motionLayer(clip) != null && !clip.eqAttempted && getOption(UNDERWATER))
                applyUnderwaterFilter(clip, true);
            clip.player.start();
            clip.loopPauseArmed = false;
            clip.loopPlaying = true;
            clip.startedAt = SystemClock.uptimeMillis();
            clip.lastHealthCheck = clip.startedAt;
            clip.lastPosition = -1;
            clip.stalledChecks = 0;
        } catch (RuntimeException e) { playbackFailed(clip); }
    }

    private static void syncLoop(Clip clip,float power) {
        if(clip==null||clip.released||!clip.ready)return;
        try{
            if(power>.0008f){
                gain(clip,power);
                if(!clip.loopPlaying){
                    clip.player.start();
                    clip.loopPlaying=true;
                    clip.startedAt=SystemClock.uptimeMillis();
                    clip.lastHealthCheck=clip.startedAt;
                    clip.lastPosition=-1;
                    clip.stalledChecks=0;
                }
            }else if(clip.loopPlaying){
                gain(clip,0f);
                clip.player.pause();
                clip.loopPlaying=false;
            }
        }catch(RuntimeException e){playbackFailed(clip);}
    }
    // Poll slowly, independently of the visual frame rate. Some devices leave
    // a MediaPlayer in a silent/stalled state without delivering onError.
    private static void checkLoopHealth(Clip clip,long now) {
        if(clip==null||clip.released||!clip.ready||!clip.loopPlaying
                ||now-clip.lastHealthCheck<1100L)return;
        clip.lastHealthCheck=now;
        try{
            int position=clip.player.getCurrentPosition();
            boolean stuck=!clip.player.isPlaying() || position==clip.lastPosition;
            clip.lastPosition=position;
            clip.stalledChecks=stuck?clip.stalledChecks+1:0;
            if(clip.stalledChecks>=3)playbackFailed(clip);
        }catch(RuntimeException e){playbackFailed(clip);}
    }
    private static boolean motionEnabled(MotionLayer layer){
        if(!getOption(layer.key))return false;
        UiState state=ui;
        if(layer==waterMotion)return state.rain||state.liquid;
        if(layer==leafMotion)return state.leaf;
        if(layer==fogMotion)return state.fog;
        return state.frost;
    }
    private static void prepareMotion(MotionLayer layer,long now){
        if(layer.clip!=null||now<layer.retryAt||missing.contains(layer.file)||!allowed())return;
        layer.retryAt=now+750L;
        layer.quietSince=0L;
        layer.clip=create(layer.file,layer.key,1f,.5f,true);
        if(layer.clip!=null)ensureTick();
    }
    private static void prepareRain(long now){
        if(rain!=null||now<rainRetryAt||!allowed()||missing.contains("rain_loop_ori"))return;
        rainRetryAt=now+750L;
        rain=create("rain_loop_ori",RAIN,1f,.5f,true);
        if(rain!=null)ensureTick();
    }
    private static void motion(MotionLayer layer, float strength,long at) {
        if(strength>0f&&(hostInactive||!allowed()||SystemClock.uptimeMillis()-at>400L))return;
        layer.updated = at;
        layer.target = getOption(layer.key) ? clamp(strength) : 0f;
        if(layer.target>0f) {
            layer.keepWarm=motionEnabled(layer);
            prepareMotion(layer,layer.updated);
        }
        if(layer.clip!=null||layer.target>0f)ensureTick();
    }
    public static void waterMotion(float strength) { WATER_INPUT.offer(.45f * clamp(strength)); }
    public static void leafMotion(float strength) { LEAF_INPUT.offer(.45f * clamp(strength)); }
    public static void fogMotion(float strength) { FOG_INPUT.offer(.30f * clamp(strength)); }
    public static void frostMotion(float strength) { FROST_INPUT.offer(.24f * clamp(strength)); }
    public static void duckSqueak(float pan) {
        postEvent(()->playVariant(duckBag, DUCK, .72f, pan),300L);
    }
    public static void leafShake(float force) {
        if (getOption("weather_haptic_leaves")) OriGramWeatherHaptics.leaves(force, true);
    }
    public static void leafTouch(float force, float pan) {
        if (getOption("weather_haptic_leaves")) OriGramWeatherHaptics.leaves(force, false);
        if (!getOption(LEAVES)) return;
        postEvent(()->playVariant(leafBag, LEAVES, .25f + .5f * clamp(force), pan),300L);
    }
    private static volatile long lastIceCrack;
    public static void iceCrack(float force, float pan) {
        if (getOption("weather_haptic_ice")) OriGramWeatherHaptics.ice(force);
        if (!getOption(ICE)) return;
        // One swipe can shatter several cells in a single frame.
        long now = SystemClock.uptimeMillis();
        if (now - lastIceCrack < 65L) return;
        lastIceCrack = now;
        postEvent(()->playVariant(iceBag, ICE, .35f + .55f * clamp(force), pan),300L);
    }
    private static void tickMotion(MotionLayer layer, long now, float dt) {
        boolean wipe = layer == fogMotion || layer == frostMotion;
        if (now - layer.updated > (wipe ? 240L : 400L) || !getOption(layer.key)
                || (layer == fogMotion && !ui.fog)
                || (layer == frostMotion && !ui.frost)) layer.target = 0f;
        if(layer.clip==null){
            if(layer.target>0f)prepareMotion(layer,now);
            return;
        }
        boolean water=layer==waterMotion, leaves=layer==leafMotion;
        float threshold = wipe ? .005f : water ? .008f : .015f;
        // Smooth dead zone, with no sudden gain jump at its upper boundary.
        float target = layer.target;
        if (layer == frostMotion && now - lastIceCrack < 220L) target = 0f;
        float gate = clamp((target - threshold * .5f) / (threshold * 1.5f));
        float desired = target * gate * gate * (3f - 2f * gate);
        Clip clip = layer.clip;
        if (!clip.ready) return;
        if (desired > 0f && !clip.loopPlaying) {
            layer.gain = 0f;
            startLoopMuted(clip);
            if (layer.clip != clip) return;
        }
        float effective = clip.loopPlaying && now - clip.startedAt < 100L ? 0f : desired;
        // Let the leaf bed settle instead of repeatedly restarting on small gestures.
        float rate=effective>layer.gain ? (wipe?14f:water?9f:leaves?4.5f:7f) : (wipe?8f:water?2.25f:leaves?2.4f:3.4f);
        layer.gain += (effective-layer.gain)*(1f-(float)Math.exp(-dt*rate));
        if(Math.abs(effective-layer.gain)<.0008f)layer.gain=effective;
        if (desired == 0f && layer.gain <= .0008f) {
            if(!clip.cachedLoop&&!rejectedLoopCache.contains(clip.file)
                    &&OriGramWeatherAudioProfile.loopFile(clip.file)!=null){
                // Adopt the processed loop only at silence, never interrupt a gesture.
                release(clip);
                layer.retryAt=0L;
                if(layer.keepWarm)prepareMotion(layer,now);
                return;
            }
            if (layer.quietSince == 0L) layer.quietSince = now;
            // Keep the same decoder and phase through brief movement pauses.
            // Send zero volume before pausing, allowing the mixer to settle.
            long linger = layer.keepWarm ? (water || leaves ? 3500L : 1800L) : 180L;
            if (clip.loopPlaying) {
                gain(clip, 0f);
                if (now - layer.quietSince >= linger) {
                    if (clip.loopPauseArmed) syncLoop(clip, 0f);
                    else clip.loopPauseArmed = true;
                }
            }
            if (!layer.keepWarm && now>=hostReuseUntil && !clip.loopPlaying
                    && now - layer.quietSince >= (water ? 1800L : 900L)) release(layer.clip);
        } else {
            layer.quietSince = 0L;
            clip.loopPauseArmed = false;
            // Never route a tiny nonzero attack through syncLoop's pause threshold.
            if (clip.loopPlaying) gain(clip, layer.gain);
        }
    }
    private static volatile int fireworksEpoch;
    // Invalidate queued events immediately when a hosting surface closes.
    static void stopFireworks(boolean keepAudibleTails) {
        fireworksEpoch++;
        if (isMuted() || !getOption(FIREWORKS)) return;
        dispatch(() -> {
            for (int i = active.size() - 1; i >= 0; --i) {
                Clip c = active.get(i);
                if (FIREWORKS.equals(c.key) && (!keepAudibleTails || c.startedAt == 0L)) release(c);
            }
            if (keepAudibleTails) return;
            for (int i = shortVoices.size() - 1; i >= 0; --i) {
                if (!FIREWORKS.equals(shortVoices.get(i).key)) continue;
                if (shortPool != null) shortPool.stop(shortVoices.get(i).id);
                shortVoices.remove(i);
            }
        });
    }
    static void firework(boolean bloom, float pan, float scale) {
        if (isMuted() || !getOption(FIREWORKS)) return;
        final int epoch = fireworksEpoch;
        // Burst.scale spans .58 to 1.48. Preserve the size of the largest shells.
        final float size = clamp((scale - .58f) / .90f);
        final float strength = bloom ? .69f + .29f * size : .095f + .035f * size;
        postEvent(() -> {
            if (epoch == fireworksEpoch) {
                playVariant(bloom ? bloomBag : riseBag, FIREWORKS, strength, pan);
            }
        }, 155L);
    }
    public static void snow(float force) {
        if (getOption(HAPTIC_SNOW)) OriGramWeatherHaptics.snow(force);
        if (!getOption(SNOW)) return;
        postEvent(()->playVariant(snowBag, SNOW, .25f + clamp(force) * .65f, .5f),300L);
    }
    private static void prepareNext(VariantBag bag, String key) {
        if (!getOption(key) || !allowed()) {
            release(bag.warm);
            return;
        }
        String file = bag.peek();
        if (file == null) return;
        if(OriGramWeatherAudioProfile.isShort(file)){
            for(String candidate:bag.files)loadShort(candidate);
            return;
        }
        if (bag.warm != null && !file.equals(bag.warm.file)) release(bag.warm);
        if (bag.warm != null) return;
        OriGramWeatherAudioProfile.request(file);
        if (!OriGramWeatherAudioProfile.ready(file)) return;
        bag.warm = create(file, key, 0f, .5f, false, true);
    }

    // Only warm categories whose visual effect is active. Calibration and
    // decoding run asynchronously, with no delay imposed on a cold first tap.
    static void warmActiveEffects(long now) {
        if(isMuted()||getVolume()==0)return;
        captureUi(false);
        if(now-lastUiWarm<250L)return;
        lastUiWarm=now;
        dispatch(()->warmActiveEffectsOnAudio(SystemClock.uptimeMillis()));
    }
    private static void warmActiveEffectsOnAudio(long now) {
        if (hostInactive || !allowed() || now - lastWarmCheck < 250L) return;
        lastWarmCheck = now;
        // A strike must not wait behind a cold rain or water decoder.
        if (ui.thunder && getOption(THUNDER)) warmThunderOnAudio();
        // Prioritize the ambience decoder at cold startup.
        keepRainWarm = ui.rain && getOption(RAIN);
        if (keepRainWarm && allowed()) {
            prepareRain(now);
            if (rain != null && (!rain.ready || (targetRain > .0008f
                    && (!rain.loopPlaying || now - rain.startedAt < 400L)))) return;
        }
        // Prepare the continuous rustle before the optional leaf touch variants.
        if (motionEnabled(leafMotion) && allowed()) {
            leafMotion.keepWarm = true;
            prepareMotion(leafMotion, now);
            if (leafMotion.clip != null && (!leafMotion.clip.ready ||
                    (leafMotion.target > .015f && (!leafMotion.clip.loopPlaying ||
                    now - leafMotion.clip.startedAt < 400L)))) return;
        }
        UiState state=ui;
        boolean water=state.water;
        boolean[] wanted = {water, water, state.frost, state.leaf,
                state.snow, state.thunder, state.thunder, water&&state.duck, state.fireworks, state.fireworks};
        // Queue the next variant in every enabled family before the rest,
        // so the first interaction is ready as early as possible.
        for (int i = 0; i < variantBags.length; i++) {
            if (wanted[i]) {
                if (!THUNDER.equals(variantKeys[i])) prepareNext(variantBags[i], variantKeys[i]);
            } else release(variantBags[i].warm);
        }
        if (!allowed()) return;
        for(MotionLayer layer:motionLayers){
            layer.keepWarm=motionEnabled(layer);
            if(layer.keepWarm)prepareMotion(layer,now);
            else {layer.target=0f;if(layer.clip!=null)ensureTick();}
        }
        keepRainWarm=ui.rain&&getOption(RAIN);
        if(keepRainWarm)prepareRain(now);
        else if(rain!=null){targetRain=0f;ensureTick();}
        for (int i = 0; i < variantBags.length; i++) {
            if (!wanted[i] || !getOption(variantKeys[i])) continue;
            VariantBag bag = variantBags[i];
            if (bag.warm != null) {
                // Calibrate remaining variants gradually on the existing worker.
                for (String file : bag.files) {
                    if (!missing.contains(file) && !OriGramWeatherAudioProfile.ready(file)) {
                        OriGramWeatherAudioProfile.request(file);
                        break;
                    }
                }
            }
        }
    }

    static void warmThunder() {
        if(isMuted()||getVolume()==0||!getOption(THUNDER))return;
        long now=SystemClock.uptimeMillis();
        captureUi(false);
        if(now-lastUiThunder<250L)return;
        lastUiThunder=now;
        dispatch(()->{if(!hostInactive&&allowed()&&ui.thunder)warmThunderOnAudio();});
    }
    private static void warmThunderOnAudio(){
        long now = SystemClock.uptimeMillis();
        if (now - lastThunderWarm < 250L) return;
        lastThunderWarm = now;
        prepareNext(nearBag, THUNDER);
        prepareNext(farBag, THUNDER);
    }

    private static boolean thunderAllowed(int token) {
        return token == thunderGeneration && ui.thunder && getOption(THUNDER) && allowed() && !hostInactive;
    }

    private static void retryThunder(VariantBag bag, float power, float pan, int attempt, int token) {
        if (attempt > MAX_THUNDER_RETRIES || !thunderAllowed(token)) return;
        handler().postDelayed(() -> {
            if (thunderAllowed(token)) playThunder(bag, power, pan, attempt, token);
        }, attempt == 1 ? 35L : 100L);
    }

    private static void playbackFailed(Clip clip) {
        if (clip == null || clip.released) return;
        if(clip.cachedLoop)rejectedLoopCache.add(clip.file);
        VariantBag bag = clip.thunderBag;
        boolean retry = bag != null && clip.startedAt == 0L;
        float power = clip.power, pan = clip.pan;
        int attempt = clip.thunderAttempt, token = clip.thunderToken;
        release(clip);
        if (retry) retryThunder(bag, power, pan, attempt + 1, token);
    }

    private static void playThunder(VariantBag bag, float power, float pan, int attempt, int token) {
        if (!thunderAllowed(token)) return;
        String file = bag.peek();
        if (file == null) {
            VariantBag other = bag == nearBag ? farBag : nearBag;
            if (other.peek() == null) return;
            playThunder(other, power, pan, attempt, token);
            return;
        }
        Clip clip = bag.warm;
        if (clip != null && (clip.released || !file.equals(clip.file))) {
            release(clip);
            clip = null;
        }
        bag.warm = null;
        if (clip == null) clip = create(file, THUNDER, power, pan, false);
        // Advance on failure as well, so the retry gets a different recording.
        bag.consume(file);
        if (clip == null) {
            retryThunder(bag, power, pan, attempt + 1, token);
            return;
        }
        clip.warming = false;
        clip.power = power;
        clip.pan = clamp(pan);
        clip.thunderBag = bag;
        clip.thunderAttempt = attempt;
        clip.thunderToken = token;
        clip.skipEqualizer = attempt > 0;
        active.add(clip);
        if (clip.ready) startPrepared(clip, false);
        final Clip pending = clip;
        // A decoder may hang without an error callback on some devices.
        handler().postDelayed(() -> {
            if (!pending.released && pending.startedAt == 0L && thunderAllowed(token))
                playbackFailed(pending);
        }, 650L);
        ensureTick();
    }

    public static void thunder(boolean near, float pan, float strength) {
        if (getOption(HAPTIC_THUNDER)) OriGramWeatherHaptics.thunder(near, strength, 0L);
        if (!getOption(THUNDER)) return;
        // A drawn channel strikes nearby. Sky flashes have only a low roll.
        float power = near ? .72f + .28f * clamp(strength) : .24f + .23f * clamp(strength);
        postEvent(()->playThunder(near ? nearBag : farBag, power, .12f + .76f * clamp(pan), 0, thunderGeneration),500L);
    }
    static void cancelThunder() { dispatch(()->cancelThunderOnAudio(false)); }
    static void transferThunder() { dispatch(()->cancelThunderOnAudio(true)); }
    private static void cancelThunderOnAudio(boolean keepAudibleTail) {
        ++thunderGeneration;
        lastThunderWarm = 0L;
        if(!keepAudibleTail){
            release(nearBag.warm);
            release(farBag.warm);
        }
        for (int i = active.size() - 1; i >= 0; i--) {
            Clip clip = active.get(i);
            if (THUNDER.equals(clip.key) && (!keepAudibleTail || clip.startedAt==0L)) release(clip);
        }
    }
    public static void rain(float strength) { RAIN_INPUT.offer(strength); }
    private static void applyRain(float strength,long at) {
        if(strength>0f&&(hostInactive||!allowed()||SystemClock.uptimeMillis()-at>1500L))return;
        if (!getOption(RAIN) && rain == null) return;
        lastRain = at;
        targetRain = getOption(RAIN) ? clamp(strength * .85f) : 0f;
        if(targetRain>0f){
            keepRainWarm=ui.rain&&getOption(RAIN);
            prepareRain(lastRain);
        }
        if (rain != null || targetRain>0f) ensureTick();
    }
    private static long lastTick,nextTickAt;
    private static boolean fading() {
        for (Clip c : active) if (c.fadeEnd > 0L) return true;
        return false;
    }
    private static void ensureTick() {
        setUiPolling(true);
        boolean fast=!active.isEmpty()||!shortVoices.isEmpty()||targetRain>.0008f||rainGain>.0008f;
        for(MotionLayer layer:motionLayers)fast|=layer.target>.0008f||layer.gain>.0008f;
        long delay=fast?20L:200L, now=SystemClock.uptimeMillis();
        if(tickPosted&&nextTickAt<=now+delay)return;
        if(tickPosted)handler().removeCallbacks(TICK);
        tickPosted=true;nextTickAt=now+delay;handler().postDelayed(TICK,delay);
    }
    private static final Runnable TICK = new Runnable() {
        @Override public void run() {
            tickPosted = false;
            if (!allowed()) { pauseOnAudio(); return; }
            long now = SystemClock.uptimeMillis();
            float dt = lastTick == 0L ? .02f : Math.min(.05f, (now - lastTick) / 1000f);
            lastTick = now;
            if (now - lastRain > 1500L || !getOption(RAIN)) targetRain = 0f;
            if (rain == null && targetRain > .0008f) prepareRain(now);
            checkLoopHealth(rain, now);
            for (MotionLayer layer : motionLayers) checkLoopHealth(layer.clip, now);
            float desiredDepth = combinedDepth(now - lastWater <= 500L ? targetDepth : 0f);
            audioDepth += (desiredDepth - audioDepth) * (1f - (float) Math.pow(.72f, dt / .1f));
            if (Math.abs(desiredDepth - audioDepth) < .005f) audioDepth = desiredDepth;
            updateMix(now,dt,null,null,0f,.5f);
            for (int i = active.size() - 1; i >= 0; i--) {
                Clip c = active.get(i);
                if (c.fadeEnd > 0L && now >= c.fadeEnd) { release(c); continue; }
                if (c.ready) gain(c, c.power);
            }
            if (rain != null && rain.ready) {
                if (targetRain > .0008f && !rain.loopPlaying) startLoopMuted(rain);
                if (rain != null) {
                    float effectiveTarget = rain.loopPlaying && now - rain.startedAt < 100L ? 0f : targetRain;
                    rainGain += (effectiveTarget-rainGain)*(1f-(float)Math.exp(-dt*(effectiveTarget>rainGain?3.5f:2.6f)));
                    if(Math.abs(effectiveTarget-rainGain)<.0008f)rainGain=effectiveTarget;
                    // Do not pause a decoder while its muted startup is in progress.
                    if (keepRainWarm && rain.loopPlaying && rainGain <= .0008f && targetRain <= .0008f) gain(rain,0f);
                    else if (targetRain <= .0008f || effectiveTarget > .0008f) syncLoop(rain,rainGain);
                    if (rain!=null&&!keepRainWarm && now>=hostReuseUntil && targetRain <= 0f && rainGain <= .0008f) release(rain);
                    else if(rain!=null&&keepRainWarm&&targetRain<=0f&&rainGain<=.0008f&&!rain.cachedLoop
                            &&!rejectedLoopCache.contains(rain.file)&&OriGramWeatherAudioProfile.loopFile(rain.file)!=null){
                        release(rain);rainRetryAt=0L;prepareRain(now);
                    }
                }
            }
            for (MotionLayer layer : motionLayers) tickMotion(layer, now, dt);
            updateShortVoices(now);
            if(hostReuseUntil!=0L&&now>=hostReuseUntil){
                hostReuseUntil=0L;
                // Do not keep a long thunder tail playing on a screen without weather.
                for(Clip c:active)if(c.fadeEnd==0L){
                    c.fadeDuration=350L;c.fadeEnd=now+c.fadeDuration;
                }
                releaseIdleWeather();
            }
            if(hostInactive&&hostReuseUntil==0L&&shortVoices.isEmpty()&&shortPool!=null)releaseShortPool();
            boolean pending = targetRain > .0008f && !missing.contains("rain_loop_ori");
            for (MotionLayer layer : motionLayers)
                pending |= layer.target > 0f && !missing.contains(layer.file);
            if (rain != null || hasMotion() || pending || hostReuseUntil!=0L || !active.isEmpty() || !shortVoices.isEmpty()) ensureTick();
            else { lastTick = 0L; mixGain=1f; setUiPolling(false); }
        }
    };
    private static boolean hostInactive;
    static void hostSeen() {
        captureUi(false);
        if(!uiHostInactive)return;
        uiHostInactive=false;
        lastUiWarm=0L;
        dispatch(()->{hostInactive=false;hostReuseUntil=0L;lastWarmCheck=0L;});
    }
    private static void releaseIdleWeather() {
        for(VariantBag bag:variantBags)release(bag.warm);
        if(shortVoices.isEmpty())releaseShortPool();
    }
    private static void fadeTargets() {
        targetRain=0f;keepRainWarm=false;
        for(MotionLayer layer:motionLayers){layer.target=0f;layer.keepWarm=false;}
    }
    static void suspendWeather() {
        uiHostInactive=true;
        eventEpoch.incrementAndGet();
        clearTargets();
        dispatch(OriGramWeatherAudio::suspendWeatherOnAudio);
    }
    private static void suspendWeatherOnAudio(){
        // Called only after the visual host grace period, not on every draw.
        if(!hostInactive){
            hostInactive=true;
            hostReuseUntil=SystemClock.uptimeMillis()+HOST_REUSE_MS;
        }
        fadeTargets();
        ensureTick();
    }
    static void fadeWeather() {
        uiHostInactive=true;
        eventEpoch.incrementAndGet();
        clearTargets();
        dispatch(OriGramWeatherAudio::fadeWeatherOnAudio);
    }
    private static void fadeWeatherOnAudio(){
        hostInactive=true;
        hostReuseUntil=0L;
        fadeTargets();
        releaseIdleWeather();
        if(rain!=null||hasMotion()||!active.isEmpty()||!shortVoices.isEmpty())ensureTick();
    }
    public static void pause() {
        eventEpoch.incrementAndGet();
        captureUi(true);
        clearTargets();
        dispatch(OriGramWeatherAudio::pauseOnAudio);
    }
    private static void pauseOnAudio(){
        setUiPolling(false);
        lastModeCheck=0L;
        // Keep hostInactive as-is: the next real hostSeen controls visibility.
        // An audio-device interruption must not fabricate a visible host.
        hostReuseUntil=0L;
        releaseShortPool();
        cancelThunderOnAudio(false);
        for (VariantBag bag : variantBags) release(bag.warm);
        lastWarmCheck = 0L;
        handler().removeCallbacks(TICK);
        tickPosted = false;
        targetRain = targetDepth = audioDepth = 0f;
        mixGain=1f;
        keepRainWarm=false;rainRetryAt=0L;
        lastWater = lastRain = 0L;
        release(rain);
        rainRetryAt = 0L;
        for (MotionLayer layer : motionLayers) {
            release(layer.clip); layer.target = layer.gain = 0f; layer.updated = layer.quietSince = layer.retryAt = 0L;layer.keepWarm=false;
        }
        while (!active.isEmpty()) release(active.get(active.size() - 1));
        lastTick = 0L;
    }
}
