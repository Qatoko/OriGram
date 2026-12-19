package org.telegram.ui.minigames;

import org.junit.Test;
import java.util.EnumSet;
import static org.junit.Assert.*;

public class CvsCharacterAudioTest {
    @Test public void allActiveRolesAndEnemiesHaveDistinctCues() {
        EnumSet<CvsSoundCue> seen=EnumSet.noneOf(CvsSoundCue.class);
        for(CvsBattleModel.Kind k:CvsBattleModel.Kind.values()) {
            CvsSoundCue cue=CvsCharacterAudio.attack(k);
            if(k==CvsBattleModel.Kind.EDITOR) assertNull(cue);
            else { assertNotNull(cue);assertTrue(seen.add(cue)); }
        }
        for(CvsBattleModel.EnemyKind k:CvsBattleModel.EnemyKind.values())
            assertTrue(seen.add(CvsCharacterAudio.strike(k)));
        assertTrue(CvsSoundCue.values().length<=64);
    }
    @Test public void equalPriorityRotatesWithoutChangingImportantPriority() {
        long mask=CvsSoundEvents.bit(CvsSoundCue.SHOT)|CvsSoundEvents.bit(CvsSoundCue.FLOODER_SHOT);
        assertEquals(CvsSoundCue.SHOT,CvsSoundEvents.highest(mask,CvsSoundCue.SHOT.ordinal()));
        assertEquals(CvsSoundCue.FLOODER_SHOT,CvsSoundEvents.highest(mask,CvsSoundCue.FLOODER_SHOT.ordinal()));
        mask|=CvsSoundEvents.bit(CvsSoundCue.SWEEP);
        assertEquals(CvsSoundCue.SWEEP,CvsSoundEvents.highest(mask,CvsSoundCue.SHOT.ordinal()));
    }
    @Test public void scamRevealOnlyOnce() {
        CvsBattleModel b=new CvsBattleModel(new CvsBattleModel.Kind[]{CvsBattleModel.Kind.WRITER});
        assertTrue(b.spawnEnemy(0,CvsBattleModel.EnemyKind.SCAM));
        CvsBattleModel.Enemy e=b.enemies[0][0];
        b.hurt(e,1,false);
        assertTrue((b.sounds.drain()&CvsSoundEvents.bit(CvsSoundCue.SCAM_REVEAL))!=0);
        b.hurt(e,1,false);
        assertEquals(0L,b.sounds.drain()&CvsSoundEvents.bit(CvsSoundCue.SCAM_REVEAL));
    }
}
