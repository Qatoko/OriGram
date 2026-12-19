package org.telegram.ui.minigames;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.EnumSet;

public class CvsEnemyAppearanceTest {
    @Test public void ordinaryEnemiesHaveDistinctProfiles() {
        EnumSet<CvsEnemyAppearance> profiles = EnumSet.noneOf(CvsEnemyAppearance.class);
        for (CvsBattleModel.EnemyKind k : CvsBattleModel.EnemyKind.values()) {
            if (k == CvsBattleModel.EnemyKind.MAX) continue;
            CvsEnemyAppearance a = CvsEnemyAppearance.forKind(k);
            assertTrue(profiles.add(a));
            assertTrue(a.torsoWidth > 0);
            assertTrue(a.limbWidth > 0);
            assertEquals(255, a.body >>> 24);
        }
        assertEquals(11, profiles.size());
    }

    @Test public void heavyAndLightSilhouettesDiffer() {
        assertTrue(CvsEnemyAppearance.AD.torsoWidth > CvsEnemyAppearance.SPAM.torsoWidth);
        assertTrue(CvsEnemyAppearance.FLOOD.limbWidth < CvsEnemyAppearance.SPAM.limbWidth);
    }
}
