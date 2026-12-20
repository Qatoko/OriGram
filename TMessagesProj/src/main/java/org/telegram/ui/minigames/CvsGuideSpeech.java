package org.telegram.ui.minigames;

/** Text-driven pseudo-language: a shared reveal/voice timeline, not a TTS engine.
 * No Android dependencies, recordings, network or random state shared with battles. */
final class CvsGuideSpeech {
    static final int VOWELS=6;
    static final class Step {
        final int end,delay,vowel;
        final float rate;
        Step(int end,int delay,int vowel,float rate){this.end=end;this.delay=delay;this.vowel=vowel;this.rate=rate;}
    }
    private CvsGuideSpeech(){}
    static Step[] plan(String text,boolean pasha,int mood){
        int[] cps=text.codePoints().toArray();
        Step[] out=new Step[cps.length];
        int[] ends=new int[cps.length];
        int pos=0;for(int i=0;i<cps.length;i++){pos+=Character.charCount(cps[i]);ends[i]=pos;}
        int seed=text.hashCode()^(pasha?0x137ba531:0x47af6821);
        int i=0,syllable=0;
        while(i<cps.length){
            int cp=cps[i];
            if(!Character.isLetterOrDigit(cp)){
                int delay=cp=='.'||cp=='!'||cp=='?'||cp=='\n'||cp==0x2026?170:cp==','||cp==':'||cp==';'||cp=='—'?105:Character.isWhitespace(cp)?34:32;
                out[i]=new Step(ends[i],delay,-1,1);i++;continue;
            }
            int end=i+1;while(end<cps.length&&Character.isLetterOrDigit(cps[end]))end++;
            // A word with multiple vowels has multiple pseudo-syllables.
            int chunk=i,lastVowel=-1;
            for(int j=i;j<end;j++){
                if(vowel(cps[j])<0)continue;
                if(lastVowel>=0){
                    int split=Math.max(lastVowel+1,j-1);
                    fill(out,ends,cps,chunk,split,vowel(cps[lastVowel]),seed,syllable++,pasha,mood,0);
                    chunk=split;
                }
                lastVowel=j;
            }
            int v=lastVowel>=0?vowel(cps[lastVowel]):Math.floorMod(seed+syllable*7,VOWELS);
            int next=end;while(next<cps.length&&cps[next]==' ')next++;
            fill(out,ends,cps,chunk,end,v,seed,syllable++,pasha,mood,next<cps.length?cps[next]:'.');
            i=end;
        }
        return out;
    }
    private static void fill(Step[] out,int[] ends,int[] cps,int start,int end,int vowel,int seed,int index,boolean pasha,int mood,int following){
        int length=end-start;if(length<=0)return;
        int h=seed^(index*0x9e3779b9);h^=h>>>16;h*=0x45d9f3b;h^=h>>>16;
        float random=(h&1023)/1023f-.5f;
        float rate=1+random*(pasha?.46f:.16f)+(float)Math.sin(index*1.6f)*(pasha?.10f:.045f);
        if(mood>0)rate+=.08f;else if(mood<0)rate-=.09f;
        if(following=='?')rate+=.14f;else if(following=='!')rate+=.09f;else if(following=='.'||following==0x2026)rate-=.09f;
        rate=pasha?Math.max(.76f,Math.min(1.33f,rate)):Math.max(.91f,Math.min(1.12f,rate));
        // Pasha's rhythm is irregular; Zapretka uses short rhythmic bleeps. Leave room for
        // each synthesized syllable to end before the next one starts.
        int total=Math.max((int)((pasha?158:94)/rate),length*(pasha?29:25))+(pasha?Math.floorMod(h,32):8);
        if(following=='?'||following=='!')total+=24;
        int base=total/length,extra=total%length;
        for(int j=start;j<end;j++)out[j]=new Step(ends[j],base+(j-start<extra?1:0),j==start?vowel:-1,rate);
    }
    private static int vowel(int cp){
        switch(Character.toLowerCase(cp)){
            case 'а':case 'я':case 'a':return 0;
            case 'э':case 'е':case 'e':return 1;
            case 'и':case 'ы':case 'i':case 'y':return 2;
            case 'о':case 'ё':case 'o':return 3;
            case 'у':case 'ю':case 'u':return 4;
            default:return -1;
        }
    }
}
