package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class CvsLimbStateTest {
    @Test public void damageChangesAttackAndMotionAndResets(){
        CvsLimbState s=new CvsLimbState();s.reset(CvsBattleModel.EnemyKind.SPAM,4);
        s.damage(75,100);assertEquals(1,s.lostArms());assertEquals(10,s.attackDamage(20));
        s.damage(60,100);assertEquals(.72f,s.speedFactor(),0f);
        s.damage(40,100);assertTrue(s.crawling());assertEquals(.35f,s.speedFactor(),0f);assertEquals(1,s.lostArms());
        s.damage(15,100);assertEquals(2,s.lostArms());assertEquals(40,s.attackDamage(20));
        s.damage(0,100);assertTrue(s.missing(CvsLimbState.HEAD));
        s.reset(CvsBattleModel.EnemyKind.SPAM,0);assertEquals(0,s.lostArms());assertFalse(s.crawling());
        s.damage(10,100);assertEquals(0,s.lostLegs());
    }
    @Test public void someCrawlersRetainBothArms(){
        CvsLimbState s=new CvsLimbState();s.reset(CvsBattleModel.EnemyKind.SPAM,5);
        s.damage(45,100);assertTrue(s.crawling());assertEquals(0,s.lostArms());
        s.damage(30,100);assertEquals(1,s.lostArms());
        s.damage(10,100);assertEquals(2,s.lostArms());
    }
    @Test public void heightAndArmorDirectionAreDistinct(){
        assertFalse(CvsAttackHeight.canHit(CvsBattleModel.Kind.PIERCER,true,false));
        assertTrue(CvsAttackHeight.canHit(CvsBattleModel.Kind.WRITER,true,false));
        assertTrue(CvsAttackHeight.canHit(CvsBattleModel.Kind.STICKER,true,false));
        assertTrue(CvsAttackHeight.canHit(CvsBattleModel.Kind.SILENT,false,true));
        assertFalse(CvsAttackHeight.canHit(CvsBattleModel.Kind.WRITER,false,true));
        assertTrue(CvsAttackHeight.protectedFrom(CvsBattleModel.EnemyKind.AD,CvsAttackHeight.FRONT));
        assertFalse(CvsAttackHeight.protectedFrom(CvsBattleModel.EnemyKind.AD,CvsAttackHeight.TOP));
        assertTrue(CvsAttackHeight.protectedFrom(CvsBattleModel.EnemyKind.PREMIUM,CvsAttackHeight.TOP));
        assertFalse(CvsAttackHeight.protectedFrom(CvsBattleModel.EnemyKind.PREMIUM,CvsAttackHeight.FRONT));
    }
}
