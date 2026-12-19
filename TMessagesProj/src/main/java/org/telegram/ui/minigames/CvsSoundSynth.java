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
        double phase=0;
        for(int i=0;i<n;i++) {
            double t=i/(double)Math.max(1,n-1);
            double f=cue.startHz+(cue.endHz-cue.startHz)*t;
            phase+=2*Math.PI*f/RATE;
            // Short attack and smooth decay: no clicks on sample boundaries.
            double env=Math.min(1,t/.09)*Math.pow(1-t,1.8);
            double sample=(Math.sin(phase)*.78+Math.sin(phase*2)*.16+Math.sin(phase*3)*.06);
            if(cue==CvsSoundCue.WAVE || cue==CvsSoundCue.BOSS)
                sample=.72*sample+.28*Math.sin(phase*.5);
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
