package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CvsActionTimelineTest {
    @Test public void attackHasWindupReleaseAndRecovery() {
        assertEquals(0f, CvsActionTimeline.attack(4.5f), .0001f);
        assertTrue(CvsActionTimeline.attack(4.72f) < 0);
        assertEquals(1f, CvsActionTimeline.attack(4.85f), .0001f);
        assertEquals(0f, CvsActionTimeline.attack(5.2f), .0001f);
        assertEquals(CvsWalkTrack.distance(4.5f), CvsWalkTrack.distance(5.2f), .0001f);
    }

    @Test public void hitAndDeathAreBounded() {
        assertEquals(0f, CvsActionTimeline.hit(6.6f), .0001f);
        assertEquals(1f, CvsActionTimeline.hit(CvsActionTimeline.HIT_START + .065f), .001f);
        assertEquals(0f, CvsActionTimeline.hit(7.1f), .0001f);
        assertEquals(0f, CvsActionTimeline.fall(8.5f), .0001f);
        assertEquals(1f, CvsActionTimeline.fall(9.35f), .0001f);
        assertEquals(0f, CvsActionTimeline.deathOpacity(9.9f), .0001f);
        assertEquals(CvsWalkTrack.distance(8.5f), CvsWalkTrack.distance(10f), .0001f);
        assertEquals(-1f, CvsActionTimeline.effectAge(4f, 5f, .5f), .0001f);
        assertEquals(.5f, CvsActionTimeline.effectAge(5.25f, 5f, .5f), .0001f);
        assertEquals(-1f, CvsActionTimeline.effectAge(5.5f, 5f, .5f), .0001f);
    }

    @Test public void attackChangesArmWithoutMovingFeet() {
        CvsSpammerRig rig = new CvsSpammerRig();
        rig.sample(100, 0, CvsActionTimeline.ATTACK_START);
        float arm = rig.skeleton.worldAngle[CvsSpammerRig.NEAR_ARM];
        rig.sample(100, 0, CvsActionTimeline.ATTACK_RELEASE);
        assertTrue(rig.skeleton.worldAngle[CvsSpammerRig.NEAR_ARM] > arm + 40);
        assertEquals(-4f, rig.skeleton.worldY[CvsSpammerRig.NEAR_FOOT], .01f);
        assertEquals(-4f, rig.skeleton.worldY[CvsSpammerRig.FAR_FOOT], .01f);
    }
}
