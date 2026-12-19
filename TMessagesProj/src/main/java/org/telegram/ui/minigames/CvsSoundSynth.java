package org.telegram.ui.minigames;

import java.io.IOException;
import java.io.OutputStream;

/** Original deterministic mono PCM synthesis; no dependencies, samples or network. */
final class CvsSoundSynth {
    static final int RATE=22050;
    private CvsSoundSynth() {}
    static void write(CvsSoundCue cue,OutputStream out) throws IOException {
        int n=RATE*cue.durationMs/1000;
        byte[] wav=new byte[44+n*2];
        ascii(wav,0,"RIFF");le(wav,4,wav.length-8,4);
        ascii(wav,8,"WAVE");ascii(wav,12,"fmt ");le(wav,16,16,4);
        le(wav,20,1,2);le(wav,22,1,2);le(wav,24,RATE,4);
        le(wav,28,RATE*2,4);le(wav,32,2,2);le(wav,34,16,2);
        ascii(wav,36,"data");le(wav,40,n*2,4);
        double phase=0, noiseLow=0;
        int rng=0x5a17b9c3 ^ cue.ordinal();
        for(int i=0;i<n;i++) {
            double t=i/(double)Math.max(1,n-1);
            double f=cue.startHz+(cue.endHz-cue.startHz)*t;
            phase+=2*Math.PI*f/RATE;
            // Short attack and smooth decay: no clicks on sample boundaries.
            double env=Math.min(1,t/.09)*Math.pow(1-t,1.8);
            double sample=(Math.sin(phase)*.78+Math.sin(phase*2)*.16+Math.sin(phase*3)*.06);
            rng^=rng<<13; rng^=rng>>>17; rng^=rng<<5;
            double noise=((rng>>>8)/8388607.5)-1;
            noiseLow+=.12*(noise-noiseLow);
            double high=noise-noiseLow;
            switch(cue) {
                case SHOT:
                    sample=.6*sample+.20*high+.15*Math.sin(phase*1.5);
                    break;
                case IMPACT:
                    sample=.48*Math.sin(phase)+.35*noiseLow+.12*high;
                    break;
                case ARMOR_HIT:
                    sample=.45*Math.sin(phase)+.22*Math.sin(phase*2.71)+.18*Math.sin(phase*4.12)+.08*high;
                    break;
                case ARMOR_BREAK:
                    sample=.26*Math.sin(phase)+.24*Math.sin(phase*2.63)+.25*noise+.15*Math.sin(phase*5.1);
                    break;
                case BLAST:
                case BOSS_DOWN:
                    sample=.4*Math.sin(phase)+.24*Math.sin(phase*.51)+.26*noiseLow+.10*high;
                    break;
                case SWEEP:
                    sample=.48*Math.sin(phase)+.21*Math.sin(phase*2.0)+.17*noiseLow;
                    sample*=.7+.3*Math.sin(t*22*Math.PI);
                    break;
                case BOT_DOWN:
                case FIGHTER_DOWN:
                    sample=.55*sample+.18*Math.sin(phase*.51)+.15*noiseLow;
                    break;
                case BOSS_CHARGE:
                    sample=(.62*sample+.22*Math.sin(phase*1.49))*(.8+.2*Math.sin(t*12*Math.PI));
                    break;
                case BOSS_PULSE:
                    sample=.56*sample+.20*Math.sin(phase*.5)+.14*high;
                    break;
                case WAVE:
                case BOSS:
                case WAVE_CLEAR:
                case STAR_READY:
                    sample=.68*sample+.22*Math.sin(phase*1.5)+.08*Math.sin(phase*2.5);
                    break;
                default: break;
            }
            sample=Math.max(-1,Math.min(1,sample));
            int pcm=(int)(32767*cue.amplitude*env*sample);
            le(wav,44+i*2,pcm,2);
        }
        out.write(wav);
    }
    private static void ascii(byte[] b,int at,String s) {
        for(int i=0;i<s.length();i++) b[at+i]=(byte)s.charAt(i);
    }
    private static void le(byte[] b,int at,int v,int count) {
        for(int i=0;i<count;i++) b[at+i]=(byte)(v>>>(8*i));
    }
}
