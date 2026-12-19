package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CvsAnimationTest {
    @Test public void childFollowsParentRotation() {
        CvsSkeleton s = new CvsSkeleton(-1, 0, 1);
        CvsSkeleton.Pose p = new CvsSkeleton.Pose(3);
        p.set(0, 2, 3, 90);
        p.set(1, 4, 0, 90);
        p.set(2, 5, 0, 0);
        s.resolve(p);
        assertEquals(2f, s.worldX[1], .001f);
        assertEquals(7f, s.worldY[1], .001f);
        assertEquals(-3f, s.worldX[2], .001f);
        assertEquals(7f, s.worldY[2], .001f);
    }

    @Test public void blendTakesShortestRotation() {
        CvsSkeleton.Pose a = new CvsSkeleton.Pose(1);
        CvsSkeleton.Pose b = new CvsSkeleton.Pose(1);
        CvsSkeleton.Pose out = new CvsSkeleton.Pose(1);
        a.set(0, 0, 2, 170);
        b.set(0, 10, 4, -170);
        CvsSkeleton.blend(a, b, .5f, out);
        assertEquals(5f, out.x[0], .001f);
        assertEquals(3f, out.y[0], .001f);
        assertEquals(180f, out.angle[0], .001f);
    }

    @Test public void walkingFeetReachGroundAndStayUpright() {
        CvsSpammerRig rig = new CvsSpammerRig();
        for (int i = 0; i < 80; i++) {
            rig.sample(i, 1f, i / 80f);
            int near = CvsSpammerRig.NEAR_FOOT, far = CvsSpammerRig.FAR_FOOT;
            assertEquals(0f, rig.skeleton.worldAngle[near], .01f);
            assertEquals(0f, rig.skeleton.worldAngle[far], .01f);
            assertEquals(-4f, Math.max(rig.skeleton.worldY[near], rig.skeleton.worldY[far]), .1f);
            assertTrue(rig.skeleton.worldY[near] <= -3.9f);
            assertTrue(rig.skeleton.worldY[far] <= -3.9f);
        }
    }

    @Test public void elbowsBendForwardAndArmsCounterSwing() {
        CvsSpammerRig rig = new CvsSpammerRig();
        int near=CvsSpammerRig.NEAR_ARM, far=CvsSpammerRig.FAR_ARM;
        int nearElbow=CvsSpammerRig.NEAR_FOREARM,farElbow=CvsSpammerRig.FAR_FOREARM;
        float[] a=rig.skeleton.worldAngle;
        for(CvsEnemyMotion motion:CvsEnemyMotion.values()) {
            rig.sample(0,1,0,0,0,0,motion);
            assertTrue(a[near] < a[far]);
            rig.sample(motion.cycle*.5f,1,0,0,0,0,motion);
            assertTrue(a[near] > a[far]);
            for(int i=0;i<80;i++) {
                float distance=motion.cycle*i/80f;
                for(float attack:new float[]{-.38f,0f,1f}) {
                    rig.sample(distance,1,0,attack,0,0,motion);
                    assertTrue(a[nearElbow]-a[near]>=0);
                    assertTrue(a[farElbow]-a[far]>=0);
                    assertTrue(a[nearElbow]-a[near]<=135.001f);
                    assertTrue(a[farElbow]-a[far]<=135.001f);
                }
            }
        }
    }

    @Test public void trackHasSmoothStopsAndNoVisibleWrap() {
        assertEquals(0f, CvsWalkTrack.distance(0), .001f);
        assertEquals(CvsWalkTrack.TRAVEL, CvsWalkTrack.distance(10), .001f);
        assertEquals(CvsWalkTrack.distance(4.5f), CvsWalkTrack.distance(5.2f), .001f);
        assertEquals(0f, CvsWalkTrack.speed(4.8f), .001f);
        assertEquals(0f, CvsWalkTrack.opacity(0), .001f);
        assertEquals(0f, CvsWalkTrack.opacity(10), .001f);
        float last = -1;
        for (int i = 0; i <= 1000; i++) {
            float d = CvsWalkTrack.distance(i / 100f);
            assertTrue(d + .0001f >= last);
            last = d;
        }
    }
}
