package org.telegram.ui.minigames;

/** Stereo-linked streaming leveler and peak protection. No allocations or
 * Android dependencies in the sample loop. Levels are RMS dBFS, not LUFS. */
final class CvsMusicDynamics {
    static final float TARGET_RMS=.13f, PEAK=.68f, MAX_BOOST=2.8f, MIN_GAIN=.30f;
    private static final float FLOOR=.004f;
    private float energy,gain,target,limiter;
    private float detectorUp,detectorDown,gainDown,gainUp,limiterUp;
    private int framesUntilUpdate,updateInterval;
    void reset(int sampleRate){
        int rate=Math.max(1,sampleRate);
        detectorUp=coefficient(rate,.055f);
        detectorDown=coefficient(rate,.42f);
        gainDown=coefficient(rate,.09f);
        gainUp=coefficient(rate,1.35f);
        limiterUp=coefficient(rate,.075f);
        updateInterval=Math.max(1,rate/100);
        framesUntilUpdate=0;
        energy=TARGET_RMS*TARGET_RMS;gain=target=limiter=1;
    }
    private static float coefficient(int rate,float seconds){
        return (float)(1-Math.exp(-1.0/(rate*seconds)));
    }
    /** One gain for all channels, preserving the stereo image. */
    float frameGain(float meanSquare,float peak,boolean enabled){
        energy+=(meanSquare-energy)*(meanSquare>energy?detectorUp:detectorDown);
        if(--framesUntilUpdate<=0){
            framesUntilUpdate=updateInterval;
            float rms=(float)Math.sqrt(Math.max(0,energy));
            // No boost during silence / very low-level noise. Soft gate
            // also avoids pushing fades and pauses up to the target level.
            float gate=Math.max(0,Math.min(1,(rms-FLOOR)/.016f));
            float raw=(float)Math.pow(TARGET_RMS/Math.max(FLOOR,rms),.80);
            raw=Math.max(MIN_GAIN,Math.min(MAX_BOOST,raw));
            target=enabled?1+(raw-1)*gate:1;
        }
        gain+=(target-gain)*(target<gain?gainDown:gainUp);
        float ceiling=enabled?PEAK:1f;
        float limit=peak>0?Math.min(1,ceiling/(peak*gain)):1;
        // Immediate gain reduction prevents a sudden orchestral accent
        // clipping; release slowly enough not to follow each waveform peak.
        if(limit<limiter)limiter=limit;
        else limiter=Math.min(limit,limiter+(1-limiter)*limiterUp);
        return gain*limiter;
    }
    static short sample(short input,float gain){
        return (short)Math.max(-32768,Math.min(32767,Math.round(input*gain)));
    }
}
