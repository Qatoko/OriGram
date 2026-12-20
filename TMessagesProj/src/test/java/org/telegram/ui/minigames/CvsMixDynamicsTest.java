package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsMixDynamicsTest {
    @Test public void isolatedAttacksKeepTheirGain(){
        CvsMixDynamics mix=new CvsMixDynamics();
        mix.observe(1,1000);
        assertEquals(1f,CvsMixDynamics.gain(CvsSoundCue.SHOT,mix.pressure(1000)),.001f);
        assertTrue(CvsMixDynamics.allowLayer(CvsSoundCue.BLAST,mix.pressure(1000)));
    }
    @Test public void crowdedCombatDucksRoutineSoundsButNotImportantSignals(){
        CvsMixDynamics mix=new CvsMixDynamics();
        for(int i=0;i<20;i++)mix.observe(6,1000+i*16);
        float busy=mix.pressure(1320);
        assertTrue(busy>8&&busy<=12);
        assertTrue(CvsMixDynamics.gain(CvsSoundCue.SHOT,busy)<.65f);
        assertTrue(CvsMixDynamics.gain(CvsSoundCue.FIGHTER_HIT,busy)>=.52f-.001f);
        assertEquals(1f,CvsMixDynamics.gain(CvsSoundCue.BOSS,busy),.001f);
        assertEquals(1f,CvsMixDynamics.gain(CvsSoundCue.COLLECT,busy),.001f);
        assertEquals(1f,CvsMixDynamics.gain(CvsSoundCue.WIFI_COLLECT,busy),.001f);
        assertFalse(CvsMixDynamics.allowLayer(CvsSoundCue.BOT_SPAWN_HEAVY,busy));
        assertFalse(CvsMixDynamics.allowLayer(CvsSoundCue.BLAST,busy));
        assertTrue(CvsMixDynamics.priority(CvsSoundCue.COLLECT)>CvsMixDynamics.priority(CvsSoundCue.IMPACT));
        assertTrue(CvsMixDynamics.priority(CvsSoundCue.BOSS)>CvsMixDynamics.priority(CvsSoundCue.WIFI_COLLECT));
        assertEquals(0f,CvsMixDynamics.weight(CvsSoundCue.COLLECT),.001f);
    }
    @Test public void attentionAndImpactsStayAboveRoutineAttacks(){
        float wave=CvsMixDynamics.baseGain(CvsSoundCue.WAVE);
        float impact=CvsMixDynamics.baseGain(CvsSoundCue.IMPACT);
        float shot=CvsMixDynamics.baseGain(CvsSoundCue.SHOT);
        assertTrue(wave>impact&&impact>shot*3);
        assertTrue(CvsMixDynamics.baseGain(CvsSoundCue.SILENT_SHOT)<shot);
        assertTrue(CvsMixDynamics.priority(CvsSoundCue.WAVE)>CvsMixDynamics.priority(CvsSoundCue.IMPACT));
        assertTrue(CvsMixDynamics.priority(CvsSoundCue.IMPACT)>CvsMixDynamics.priority(CvsSoundCue.SHOT));
        assertEquals(1f,CvsMixDynamics.gain(CvsSoundCue.STAR_READY,12),.001f);
        assertTrue(CvsMixDynamics.skipRoutine(CvsSoundCue.SHOT,8,true));
        assertFalse(CvsMixDynamics.skipRoutine(CvsSoundCue.SHOT,8,false));
        assertFalse(CvsMixDynamics.skipRoutine(CvsSoundCue.WAVE,12,true));
    }
    @Test public void releaseIsGradualAndPauseClearsPressure(){
        CvsMixDynamics mix=new CvsMixDynamics();
        mix.observe(6,1000);mix.observe(6,1000);
        float initial=mix.pressure(1000),later=mix.pressure(1450);
        assertTrue(later>0&&later<initial);
        assertEquals(1f,CvsMixDynamics.gain(CvsSoundCue.SHOT,mix.pressure(4000)),.001f);
        mix.observe(6,4000);mix.reset();
        assertEquals(0f,mix.pressure(4010),.001f);
    }
}
