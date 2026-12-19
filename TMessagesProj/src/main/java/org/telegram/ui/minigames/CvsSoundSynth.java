package org.telegram.ui.minigames;

import java.io.IOException;
import java.io.OutputStream;

/** Original deterministic mono PCM synthesis; no dependencies, samples or network. */
final class CvsSoundSynth {
    static final int RATE=22050;
    private CvsSoundSynth() {}
    static void write(CvsSoundCue cue,OutputStream out) throws IOException {
        write(cue,out,0);
    }
    static void write(CvsSoundCue cue,OutputStream out,int variant) throws IOException {
        int n=RATE*cue.durationMs/1000;
        byte[] wav=new byte[44+n*2];
        ascii(wav,0,"RIFF");le(wav,4,wav.length-8,4);
        ascii(wav,8,"WAVE");ascii(wav,12,"fmt ");le(wav,16,16,4);
        le(wav,20,1,2);le(wav,22,1,2);le(wav,24,RATE,4);
        le(wav,28,RATE*2,4);le(wav,32,2,2);le(wav,34,16,2);
        ascii(wav,36,"data");le(wav,40,n*2,4);
        double phase=0, noiseLow=0;
        int rng=0x5a17b9c3 ^ cue.ordinal() ^ (variant*0x45d9f3b);
        double pitch=variant==1?.94:variant==2?1.06:variant==3?1.12:1;
        double onset=variant==1?.12:variant==2?.20:variant==3?.25:.16;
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
                case BOT_SPAWN_LIGHT:
                case BOT_SPAWN_MEDIUM:
                case BOT_SPAWN_HEAVY:
                    // Low mechanical fallback, rather than a notification-like chirp.
                    sample=(.48*noiseLow+.15*high+.24*Math.sin(phase)+.13*Math.sin(phase*2.7))
                            *(.72+.28*Math.cos(t*18*Math.PI));
                    env=Math.min(1,t/.12)*Math.min(1,(1-t)/.18);
                    break;
                case BATTERY_DROP:
                    sample=.44*Math.sin(phase)+.29*Math.sin(phase*2.71)+.18*high+.09*noiseLow;
                    break;
                case EYE_DROP:
                    sample=.78*Math.sin(phase+1.6*Math.sin(8*t))+.12*noiseLow+.1*Math.sin(phase*2);
                    break;
                case BATTERY:
                    // Short, rounded two-tone electrical confirmation.
                    sample=.63*Math.sin(2*Math.PI*cue.startHz*pitch*i/RATE)
                            +.24*Math.sin(2*Math.PI*cue.endHz*pitch*i/RATE);
                    env=Math.min(1,t/.10)*Math.pow(1-t,2.1);
                    break;
                case EYE:
                    // A softer, lower elastic plop with a fixed, gentle tail.
                    sample=.78*Math.sin(phase*pitch+1.1*Math.sin(7*t))+.12*Math.sin(phase*2*pitch);
                    env=Math.min(1,t/.12)*Math.pow(1-t,2.4);
                    break;
                case WIFI_COLLECT:
                    // A mechanical release, a short flowing electrical texture,
                    // then three soft packets confirming the wallet credit.
                    // All parts share a single PCM voice, including offline.
                    double seconds=i/(double)RATE;
                    double latch=seconds<.10?Math.min(1,seconds/.006)*Math.exp(-seconds*53)*(1-seconds/.10):0;
                    double flow=window(seconds,.035,.43,.045,.12);
                    double flowTone=2*Math.PI*(170*seconds-75*seconds*seconds);
                    sample=latch*(.55*high+.42*Math.sin(2*Math.PI*180*seconds))
                            +flow*(.36*noiseLow+.14*high+.24*Math.sin(flowTone)+.08*Math.sin(flowTone*2.02));
                    for(int note=0;note<3;note++){
                        double start=.27+note*.105;
                        double local=(seconds-start)/.24;
                        if(local<0||local>1)continue;
                        double freq=cue.startHz*pitch*Math.pow(2,note/2.0);
                        double envelope=Math.min(1,local/.13)*Math.pow(1-local,2.6);
                        sample+=(.47-note*.055)*Math.sin(2*Math.PI*freq*(seconds-start))*envelope;
                    }
                    env=window(seconds,0,(n-1)/(double)RATE,.005,.03);
                    break;
                case SHOT:
                    sample=.6*sample+.20*high+.15*Math.sin(phase*1.5);
                    break;
                case IMPACT:
                    sample=.48*Math.sin(phase)+.35*noiseLow+.12*high;
                    break;
                case FIGHTER_HIT:
                    sample=.42*Math.sin(phase)+.44*noiseLow+.09*high;
                    env=Math.min(1,t/.045)*Math.pow(1-t,2.1);
                    break;
                case ARMOR_HIT:
                    sample=.45*Math.sin(phase)+.22*Math.sin(phase*2.71)+.18*Math.sin(phase*4.12)+.08*high;
                    break;
                case ARMOR_BREAK:
                    sample=.26*Math.sin(phase)+.24*Math.sin(phase*2.63)+.25*noise+.15*Math.sin(phase*5.1);
                    break;
                case DEFEAT:
                    sample=.48*Math.sin(phase)+.23*Math.sin(phase*1.49)+.17*noiseLow+.12*high;
                    sample*=.74+.26*Math.cos(t*8*Math.PI);
                    break;
                case BLAST:
                case BOSS_DOWN:
                case MINE_POP:
                case GIANT_STRIKE:
                    // Body below the recorded transient, with a speaker-audible
                    // upper harmonic and a decaying rumble rather than a beep.
                    double bodyTime=i/(double)RATE;
                    double bodyPhase=2*Math.PI*(115*bodyTime-40*bodyTime*bodyTime);
                    double bodyAttack=Math.min(1,t/.045);
                    sample=(.48*Math.sin(bodyPhase)+.19*Math.sin(bodyPhase*2.03)
                            +.24*noiseLow+.09*high);
                    env=bodyAttack*Math.pow(1-t,1.5);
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
                case COLLECT:
                case STAR_READY:
                    // Two soft, stable bell tones rather than a rising electronic sweep.
                    double a=t;
                    double b=Math.max(0,t-onset)/(1-onset);
                    double first=Math.sin(2*Math.PI*cue.startHz*pitch*i/RATE);
                    double second=Math.sin(2*Math.PI*cue.endHz*pitch*(i-onset*n)/RATE);
                    double e1=Math.min(1,a/.085)*Math.pow(1-a,2.1);
                    double e2=t<onset?0:Math.min(1,b/.10)*Math.pow(1-b,2.3);
                    sample=.69*first*e1+.40*second*e2
                            +.045*Math.sin(4*Math.PI*cue.startHz*pitch*i/RATE)*e1;
                    env=1;
                    break;
                case BOSS:
                    // Long one-voice mechanical sequence. No notification
                    // melody: latch, motor, five relays, settling chassis.
                    double bossTime=i/(double)RATE;
                    double latchAge=bossTime-.025;
                    double lock=latchAge>=0&&latchAge<.17?
                            Math.min(1,latchAge/.008)*Math.exp(-latchAge*26)*(1-latchAge/.17):0;
                    double motor=window(bossTime,.13,1.98,.16,.29);
                    double motorPhase=2*Math.PI*(54*bossTime+24*bossTime*bossTime);
                    double motorSignal=.42*Math.sin(motorPhase)+.19*Math.sin(motorPhase*2.02)
                            +.12*Math.sin(motorPhase*3.07)+.18*noiseLow;
                    sample=lock*(.55*high+.32*Math.sin(2*Math.PI*180*latchAge))
                            +motor*motorSignal*(.86+.14*Math.sin(bossTime*49));
                    for(int relay=0;relay<3;relay++){
                        double relayAge=bossTime-(1.35+relay*.27);
                        if(relayAge>=0&&relayAge<.22){
                            double hit=Math.min(1,relayAge/.009)*Math.exp(-relayAge*17)*(1-relayAge/.22);
                            sample+=hit*(.23*high+.18*Math.sin(2*Math.PI*(220+relay*27)*relayAge));
                        }
                    }
                    double settleAge=bossTime-2.24;
                    if(settleAge>=0&&settleAge<.52){
                        double settle=Math.min(1,settleAge/.018)*Math.pow(1-settleAge/.52,2);
                        sample+=settle*(.39*Math.sin(2*Math.PI*(96*settleAge-18*settleAge*settleAge))
                                +.22*noiseLow+.14*Math.sin(2*Math.PI*192*settleAge));
                    }
                    env=window(bossTime,0,(n-1)/(double)RATE,.005,.04);
                    break;
                case WAVE:
                case WAVE_CLEAR:
                    sample=.68*sample+.22*Math.sin(phase*1.5)+.08*Math.sin(phase*2.5);
                    break;
                case FLOODER_SHOT:
                    sample=(.48*sample+.28*high)*(.65+.35*Math.cos(t*6*Math.PI));
                    break;
                case VOICE_WAVE:
                    sample=(.5*Math.sin(phase)+.2*Math.sin(phase*2)+.18*Math.sin(phase*3.1))*(.8+.2*Math.cos(t*8*Math.PI));
                    break;
                case STICKER_THROW:
                    sample=.45*Math.sin(phase)+.34*high+.12*noiseLow;
                    break;
                case STICKER_LAND:
                    sample=.48*Math.sin(phase)+.35*noiseLow+.12*high;
                    break;
                case MODERATOR_SHOT:
                    sample=.42*Math.sin(phase)+.23*Math.sin(phase*1.41)+.18*Math.sin(phase*2.83)+.08*high;
                    break;
                case REPOSTER_SHOT:
                    sample=(.62*sample+.18*Math.sin(phase*1.5))*(.55+.45*Math.cos(t*4*Math.PI));
                    break;
                case SILENT_SHOT:
                    sample=.68*Math.sin(phase)+.17*Math.sin(phase*.5)+.1*noiseLow;
                    break;
                case REACTOR_SHOT:
                case REACTOR_CHAIN:
                    sample=.50*Math.sin(phase)+.23*Math.sin(phase*1.25)+.16*Math.sin(phase*1.5);
                    break;
                case SHIELD_HIT:
                    sample=.38*Math.sin(phase)+.26*Math.sin(phase*2.42)+.18*noiseLow+.12*high;
                    break;
                case SPAM_STRIKE:
                    sample=.52*Math.sin(phase)+.26*noiseLow+.12*high;
                    break;
                case SCAM_REVEAL:
                    sample=(.55*sample+.25*Math.sin(phase*1.77))*(.7+.3*Math.cos(t*10*Math.PI));
                    break;
                case SCAM_STRIKE:
                    sample=.46*sample+.34*high+.1*noiseLow;
                    break;
                case FLOOD_JAM:
                    sample=(.45*sample+.25*high)*(.6+.4*Math.cos(t*12*Math.PI));
                    break;
                case AD_STRIKE:
                    sample=.55*Math.sin(phase)+.27*noiseLow+.1*Math.sin(phase*2.3);
                    break;
                case PREMIUM_STRIKE:
                    sample=.42*Math.sin(phase)+.24*Math.sin(phase*2.71)+.16*Math.sin(phase*4.12)+.08*high;
                    break;
                case THIEF_STRIKE:
                    sample=.48*sample+.28*high;
                    break;
                case THIEF_STEAL:
                    sample=(.6*sample+.23*Math.sin(phase*1.5))*(.75+.25*Math.cos(t*8*Math.PI));
                    break;
                case CHANNEL_STRIKE:
                    sample=.38*Math.sin(phase)+.26*Math.sin(phase*2)+.17*Math.sin(phase*3)+.09*noiseLow;
                    break;
                case CHANNEL_SUMMON:
                    sample=(.48*sample+.25*Math.sin(phase*1.5))*(.55+.45*Math.cos(t*6*Math.PI));
                    break;
                case DIG_START:
                    sample=(.43*Math.sin(phase)+.27*noiseLow+.22*high)*(.65+.35*Math.cos(t*22*Math.PI));break;
                case DIG_EMERGE:
                    sample=.48*Math.sin(phase)+.25*noiseLow+.14*high;break;
                case DIG_STRIKE:
                    sample=.54*Math.sin(phase)+.28*noiseLow;break;
                case BAIT_MESSAGE:
                    sample=(.62*Math.sin(phase)+.22*Math.sin(phase*1.5))*(.65+.35*Math.cos(t*6*Math.PI));
                    break;
                case BAIT_STRIKE:
                    sample=.6*sample+.18*high;
                    break;
                case GHOST_STRIKE:
                case GHOST_PHASE:
                    sample=.52*Math.sin(phase+1.6*Math.sin(t*8*Math.PI))+.18*Math.sin(phase*.5)+.19*noiseLow;
                    break;
                default: break;
            }
            // Add a small audible harmonic to deep effects on phone speakers.
            if(cue!=CvsSoundCue.BOSS && !cue.resourceChime() && (cue.startHz+cue.endHz)*.5<220)
                sample=.78*sample+.22*Math.sin(phase*3);
            sample=Math.max(-1,Math.min(1,sample));
            double signal=cue.amplitude*env*sample*(cue.resourceChime()?2.8:2.1);
            int pcm=(int)(32767*Math.max(-.92,Math.min(.92,signal)));
            le(wav,44+i*2,pcm,2);
        }
        // A bounded second pass at bank creation, not during playback.
        // Match RMS while protecting the strongest transients and preserving the envelope.
        normalize(wav,n,cue);
        out.write(wav);
    }
    private static double window(double time,double start,double end,double attack,double release){
        if(time<=start||time>=end)return 0;
        return Math.min(1,Math.min((time-start)/attack,(end-time)/release));
    }
    private static void normalize(byte[] wav,int n,CvsSoundCue cue){
        if(n<=0)return;
        double energy=0;int peak=0;
        for(int i=44;i<wav.length;i+=2){
            int pcm=(short)((wav[i]&255)|(wav[i+1]<<8));
            energy+=(double)pcm*pcm;peak=Math.max(peak,Math.abs(pcm));
        }
        if(peak==0)return;
        double rms=Math.sqrt(energy/n)/32768.0;
        double gain=CvsAudioBalance.effectGain(rms,peak/32768.0,cue);
        for(int i=44;i<wav.length;i+=2){
            int pcm=(short)((wav[i]&255)|(wav[i+1]<<8));
            le(wav,i,(int)Math.round(pcm*gain),2);
        }
    }
    private static void ascii(byte[] b,int at,String s) {
        for(int i=0;i<s.length();i++) b[at+i]=(byte)s.charAt(i);
    }
    private static void le(byte[] b,int at,int v,int count) {
        for(int i=0;i<count;i++) b[at+i]=(byte)(v>>>(8*i));
    }
}
