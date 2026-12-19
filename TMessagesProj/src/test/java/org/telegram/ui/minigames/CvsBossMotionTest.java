package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;

public class CvsBossMotionTest {
    @Test public void envelopesAreBoundedAndDeterministic() {
        for(int i=0;i<=200;i++) {
            float t=i/100f;
            float[] values={CvsBossMotion.entrance(t),CvsBossMotion.charge(t),
                    CvsBossMotion.pulse(t),CvsBossMotion.summon(t),CvsBossMotion.death(t),CvsBossMotion.opacity(t)};
            for(float v:values) assertTrue(v>=0 && v<=1);
        }
        assertEquals(0f,CvsBossMotion.entrance(0),.001f);
        assertEquals(1f,CvsBossMotion.entrance(.65f),.001f);
        assertEquals(0f,CvsBossMotion.opacity(1.6f),.001f);
    }

    @Test public void onlyRelevantPortsOpenAndDefeatClosesThem() {
        CvsBossState b=new CvsBossState(); b.start();
        b.warningLane=2; b.warningTime=.4f;
        assertTrue(CvsBossMotion.portOpen(b,2)>.35f);
        assertEquals(0f,CvsBossMotion.portOpen(b,0),.001f);
        b.summonLane=0; b.summonAge=0;
        assertEquals(1f,CvsBossMotion.portOpen(b,0),.001f);
        b.active=false; b.defeated=true;
        assertEquals(0f,CvsBossMotion.portOpen(b,2),.001f);
    }

    @Test public void phaseTransitionRecordedOnce() {
        CvsBossState b=new CvsBossState(); b.start();
        b.hp=CvsBossState.MAX_HP*.5f; b.updatePhase();
        assertEquals(2,b.phase); assertEquals(0f,b.phaseAge,.001f);
        b.advanceVisuals(.2f); b.updatePhase();
        assertEquals(.2f,b.phaseAge,.001f);
        b.hp=CvsBossState.MAX_HP*.25f; b.updatePhase();
        assertEquals(3,b.phase); assertEquals(0f,b.phaseAge,.001f);
    }
}
