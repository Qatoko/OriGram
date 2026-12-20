package org.telegram.ui.minigames;

import java.io.IOException;
import java.io.OutputStream;

/** Small original formant synthesizer: six vowel shapes per mentor. The voice
 * reference recordings informed only the approximate pitch range; the PCM is
 * newly synthesized locally and does not contain portions of those recordings. */
final class CvsGuideSynth {
    static final int RATE=22050;
    static final int LENGTH=(int)(RATE*.144);
    private static final double[][] FORMANTS={
        {760,1220,2600},{490,2050,2800},{300,2290,3100},
        {540,900,2450},{330,800,2300},{420,1450,2700}
    };
    private CvsGuideSynth(){}
    static short[] syllable(boolean pasha,int vowel){
        double[] f=FORMANTS[Math.floorMod(vowel,FORMANTS.length)];
        short[] pcm=new short[LENGTH];
        double phase=0,low=0;int noise=(pasha?7919:104729)+vowel*17;
        double fundamental=pasha?155:250;
        for(int i=0;i<pcm.length;i++){
            double t=i/(double)RATE,u=i/(double)(pcm.length-1);
            double contour=pasha?1+.13*Math.sin(u*Math.PI*2.15)-.07*u:1+.055*Math.sin(u*Math.PI)-.035*u;
            phase+=2*Math.PI*fundamental*contour/RATE;
            noise=noise*1664525+1013904223;
            double n=((noise>>>8)&65535)/32768.0-1;
            low=.72*low+.28*n;
            double sum=0;
            for(int h=1;h<=18;h++){
                double hz=h*fundamental*contour;
                if(hz>RATE*.44)break;
                double color=.10/h;
                for(int k=0;k<3;k++){
                    double target=f[k]*(pasha?.94:1.13),band=k==0?130:k==1?220:350;
                    double z=(hz-target)/band;
                    color+=(k==0?1:k==1?.65:.27)*Math.exp(-z*z*.5)/Math.sqrt(h);
                }
                sum+=color*Math.sin(phase*h+(pasha?.06:.025)*Math.sin(phase*.5)*h);
            }
            double onset=Math.min(1,u/.12),release=Math.min(1,(1-u)/.24);
            double envelope=onset*onset*release*release;
            double breath=(1-Math.min(1,u/.20))*(n-low)*(pasha?.10:.055);
            double signal=Math.tanh(sum*(pasha?.67:.57)+breath+(pasha?.035:.018)*low);
            pcm[i]=(short)Math.round(15000*envelope*signal);
        }
        return pcm;
    }
    static void write(boolean pasha,int vowel,OutputStream out)throws IOException{
        short[] pcm=syllable(pasha,vowel);
        ascii(out,"RIFF");le(out,36+pcm.length*2,4);ascii(out,"WAVEfmt ");le(out,16,4);
        le(out,1,2);le(out,1,2);le(out,RATE,4);le(out,RATE*2,4);le(out,2,2);le(out,16,2);
        ascii(out,"data");le(out,pcm.length*2,4);
        for(short value:pcm)le(out,value,2);
    }
    private static void ascii(OutputStream out,String value)throws IOException{for(int i=0;i<value.length();i++)out.write(value.charAt(i));}
    private static void le(OutputStream out,int value,int bytes)throws IOException{for(int i=0;i<bytes;i++)out.write((value>>>(8*i))&255);}
}
