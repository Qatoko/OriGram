package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class CvsPortraitMotionTest {
    @Test public void feetLiftOnlyDuringSwingAndArmsCounterMove(){
        for(CvsEnemyMotion m:CvsEnemyMotion.values()){
            for(int i=0;i<100;i++){
                float phase=i/100f;
                float lift=CvsPortraitMotion.lift(phase,m.stance);
                assertTrue(lift>=0 && lift<=1);
                if(phase<=m.stance)assertEquals(0,lift,.0001f);
                assertEquals(-CvsPortraitMotion.travel(phase,m.stance),
                        CvsPortraitMotion.shoulder(phase,m.stance),.0001f);
            }
            assertEquals(CvsPortraitMotion.travel(0,m.stance),CvsPortraitMotion.travel(1,m.stance),.0001f);
        }
    }
}
