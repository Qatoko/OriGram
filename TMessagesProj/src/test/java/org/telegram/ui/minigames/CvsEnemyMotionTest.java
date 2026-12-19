package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.EnumSet;

public class CvsEnemyMotionTest {
    @Test public void allProfilesHaveDistinctMotionAndStrikeAtDamageEvent() {
        EnumSet<CvsEnemyMotion> seen = EnumSet.noneOf(CvsEnemyMotion.class);
        for (CvsBattleModel.EnemyKind k : CvsBattleModel.EnemyKind.values()) {
            if (k == CvsBattleModel.EnemyKind.MAX) continue;
            CvsEnemyMotion m = CvsEnemyMotion.forKind(k);
            assertTrue(seen.add(m));
            assertEquals(0f, m.attack(0,k.interval), .001f);
            assertEquals(1f, m.attack(k.strikeTime(),k.interval), .001f);
            assertEquals(0f, m.attack(k.interval,k.interval), .001f);
            assertTrue(m.windup < k.strikeTime() && m.cycle > 0);
        }
        assertEquals(11,seen.size());
    }

    @Test public void allRigTransformsRemainFinite() {
        CvsSpammerRig rig = new CvsSpammerRig();
        for (CvsEnemyMotion m : CvsEnemyMotion.values()) {
            for (int i = 0; i <= 80; i++) {
                rig.sample(i * m.cycle / 80, 1, i / 60f, m.attack(.35f, 1.1f), .2f, 0, m);
                for (int j = 0; j < CvsSpammerRig.COUNT; j++) {
                    assertTrue(Float.isFinite(rig.skeleton.worldX[j]));
                    assertTrue(Float.isFinite(rig.skeleton.worldY[j]));
                    assertTrue(Float.isFinite(rig.skeleton.worldAngle[j]));
                }
            }
        }
    }

    @Test public void ghostFloatsAndDoesNotFallLikeHeavyRobot() {
        assertTrue(CvsEnemyMotion.GHOST.bodyLift(.3f, 0) > 0);
        assertEquals(0f, CvsEnemyMotion.GHOST.bodyLift(.3f, 1), .001f);
        assertEquals(0f, CvsEnemyMotion.AD.bodyLift(.3f, 0), .001f);
        assertTrue(CvsEnemyMotion.GHOST.fallAngle < CvsEnemyMotion.AD.fallAngle);
        assertTrue(CvsEnemyMotion.FLOOD.cycle < CvsEnemyMotion.SPAM.cycle);
    }
}
