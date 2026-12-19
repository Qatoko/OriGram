package org.telegram.ui.minigames;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class CvsSoundTest {
    @Test public void oldMusicSliderMigratesToNewHeadroom(){
        assertEquals(40,CvsAudioBalance.migrateMusic(8));
        assertEquals(0,CvsAudioBalance.migrateMusic(0));
        assertEquals(100,CvsAudioBalance.migrateMusic(42));
        assertEquals(.72f*.08f,CvsAudioBalance.MUSIC_BUS*.40f,.00001f);
        assertTrue(CvsAudioBalance.effectGain(.05,.20,CvsSoundCue.SHOT)>1);
        assertTrue(CvsAudioBalance.effectGain(.30,.95,CvsSoundCue.BOSS)<=CvsAudioBalance.EFFECT_PEAK/.95+.00001);
    }
    @Test public void calibratedGroupsKeepHeadroom(){
        assertTrue(.933f*CvsAudioBalance.groupedGain(CvsSoundCue.IMPACT,2)<=.64f);
        assertTrue(.195f*CvsAudioBalance.groupedGain(CvsSoundCue.FIGHTER_HIT,0)<=.115f);
        assertTrue(.948f*CvsAudioBalance.groupedGain(CvsSoundCue.BOSS,2)<=.64f);
        assertTrue(CvsAudioBalance.EFFECTS_BUS<1);
        assertTrue(CvsAudioBalance.effectGain(.19,.95,CvsSoundCue.BLAST)*.95<=.640001);
        assertEquals(CvsSoundCue.COLLECT,CvsSoundEvents.highest(
                CvsSoundEvents.bit(CvsSoundCue.COLLECT)|CvsSoundEvents.bit(CvsSoundCue.BATTERY_DROP)));
    }
    @Test public void gatesRepeatedCuesAndGlobalBurst() {
        CvsSoundGate gate=new CvsSoundGate();
        assertTrue(gate.allow(CvsSoundCue.SELECT,1000));
        assertFalse(gate.allow(CvsSoundCue.PLACE,1010));
        assertTrue(gate.allow(CvsSoundCue.PLACE,1024));
        assertFalse(gate.allow(CvsSoundCue.SELECT,1040));
        assertTrue(gate.allow(CvsSoundCue.SELECT,1065));
        gate.reset();
        assertTrue(gate.allow(CvsSoundCue.SELECT,1065));
    }

    @Test public void resourceChimeVariantsDifferAndKeepSmoothEnds() throws Exception {
        for(CvsSoundCue cue:new CvsSoundCue[]{CvsSoundCue.COLLECT,CvsSoundCue.STAR_READY}) {
            ByteArrayOutputStream previous=new ByteArrayOutputStream();
            CvsSoundSynth.write(cue,previous,0);
            for(int v=1;v<=3;v++) {
                ByteArrayOutputStream next=new ByteArrayOutputStream();
                CvsSoundSynth.write(cue,next,v);
                byte[] wav=next.toByteArray();
                assertFalse(Arrays.equals(previous.toByteArray(),wav));
                assertEquals(0,wav[44]);assertEquals(0,wav[45]);
                assertEquals(0,wav[wav.length-1]);assertEquals(0,wav[wav.length-2]);
                previous=next;
            }
        }
        assertTrue(CvsSoundCue.MODERATOR_SHOT.playbackGain()<CvsSoundCue.AD_STRIKE.playbackGain());
    }
    @Test public void bossEntranceBypassesOnlyGlobalSpacing(){
        CvsSoundGate gate=new CvsSoundGate();
        assertTrue(gate.allow(CvsSoundCue.IMPACT,1000));
        assertTrue(gate.allow(CvsSoundCue.BOSS,1001));
        assertFalse(gate.allow(CvsSoundCue.BOSS,1100));
        assertFalse(gate.allow(CvsSoundCue.IMPACT,1010));
        assertEquals(1f,CvsSoundLayers.mainGain(CvsSoundCue.BOSS,true),.001f);
    }
    @Test public void secondaryVoicesAreBoundedAndOptional(){
        assertFalse(CvsSoundLayers.allow(CvsSoundCue.SHOT,1000,0,true,true));
        assertFalse(CvsSoundLayers.allow(CvsSoundCue.BLAST,1000,1100,true,true));
        assertFalse(CvsSoundLayers.allow(CvsSoundCue.BLAST,1000,0,false,true));
        assertFalse(CvsSoundLayers.allow(CvsSoundCue.BLAST,1000,0,true,false));
        assertTrue(CvsSoundLayers.allow(CvsSoundCue.BLAST,1000,0,true,true));
        assertTrue(CvsSoundLayers.allow(CvsSoundCue.WIFI_COLLECT,1000,0,true,true));
        assertTrue(CvsSoundLayers.mainGain(CvsSoundCue.BLAST,true)<1);
        assertEquals(1f,CvsSoundLayers.mainGain(CvsSoundCue.WIFI_COLLECT,true),.001f);
        assertTrue(CvsSoundCue.values().length<=64);
    }
    @Test public void allSamplesAreDeterministicValidPcm() throws Exception {
        for(CvsSoundCue cue:CvsSoundCue.values()) {
            ByteArrayOutputStream a=new ByteArrayOutputStream(),b=new ByteArrayOutputStream();
            CvsSoundSynth.write(cue,a);CvsSoundSynth.write(cue,b);
            byte[] wav=a.toByteArray();
            assertArrayEquals(wav,b.toByteArray());
            assertEquals(44+2*(CvsSoundSynth.RATE*cue.durationMs/1000),wav.length);
            assertEquals("RIFF",new String(Arrays.copyOfRange(wav,0,4),"US-ASCII"));
            assertEquals("WAVE",new String(Arrays.copyOfRange(wav,8,12),"US-ASCII"));
            assertEquals("data",new String(Arrays.copyOfRange(wav,36,40),"US-ASCII"));
            assertEquals(0,wav[44]);assertEquals(0,wav[45]);
            assertEquals(0,wav[wav.length-1]);assertEquals(0,wav[wav.length-2]);
            int peak=0;
            for(int i=44;i<wav.length;i+=2)
                peak=Math.max(peak,Math.abs((short)((wav[i]&255)|(wav[i+1]<<8))));
            assertTrue(peak>0 && peak<=32768*CvsAudioBalance.EFFECT_PEAK+1);
            double energy=0;
            for(int i=44;i<wav.length;i+=2){
                double sample=(short)((wav[i]&255)|(wav[i+1]<<8))/32768.0;
                energy+=sample*sample;
            }
            double rms=Math.sqrt(energy/((wav.length-44)/2));
            assertTrue(cue.name()+" RMS "+rms,rms>.025 && rms<=.23);
        }
    }
}
