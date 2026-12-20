package org.telegram.ui.minigames;

/** Six 80-ms original rks_bleep.mp3 grains at 12 kHz (IMA-ADPCM).
 * Sources at 0.000, 0.515, 1.105, 1.465, 2.045 and 3.085 seconds.
 * Rest of each 144-ms playback buffer is silent; pitch is not stretched. */
final class CvsZapretkaVoice {
    private static final String[] GRAINS={
        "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"
    };
    private static final String ALPHABET="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    private static final int[] STEP={
        7,8,9,10,11,12,13,14,16,17,19,21,23,25,28,31,34,37,41,45,50,55,60,66,73,80,88,97,107,118,130,
        143,157,173,190,209,230,253,279,307,337,371,408,449,494,544,598,658,724,796,876,963,1060,1166,
        1282,1411,1552,1707,1878,2066,2272,2499,2749,3024,3327,3660,4026,4428,4871,5358,5894,6484,
        7132,7845,8630,9493,10442,11487,12635,13899,15289,16818,18500,20350,22385,24623,27086,29794,32767
    };
    private static final int[] INDEX={-1,-1,-1,-1,2,4,6,8};
    private CvsZapretkaVoice(){}
    static short[] syllable(int variant,int length){
        String data=GRAINS[Math.floorMod(variant,GRAINS.length)];
        short[] original=new short[1728];
        int acc=0,bits=0,pos=0,pred=0,index=25;
        for(int i=0;i<data.length();i++){
            int digit=ALPHABET.indexOf(data.charAt(i));
            acc=(acc<<6)|digit;bits+=6;
            if(bits<8)continue;
            bits-=8;int value=(acc>>>bits)&255;
            for(int shift=0;shift<8;shift+=4){
                int code=(value>>>shift)&15,step=STEP[index],delta=step>>3;
                if((code&4)!=0)delta+=step;
                if((code&2)!=0)delta+=step>>1;
                if((code&1)!=0)delta+=step>>2;
                pred=Math.max(-32768,Math.min(32767,pred+((code&8)==0?delta:-delta)));
                index=Math.max(0,Math.min(88,index+INDEX[code&7]));
                original[pos++]=(short)pred;
            }
        }
        if(pos>0)original[pos-1]=0;
        short[] pcm=new short[length];
        for(int i=0;i<length;i++){
            double x=i*(original.length-1.0)/(length-1);
            int j=(int)x,k=Math.min(original.length-1,j+1);
            pcm[i]=(short)Math.round(original[j]+(original[k]-original[j])*(x-j));
        }
        pcm[0]=pcm[length-1]=0;
        return pcm;
    }
}
