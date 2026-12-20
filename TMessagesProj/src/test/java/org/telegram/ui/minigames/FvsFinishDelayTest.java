package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsFinishDelayTest {
    @Test public void outcomeIsFixedButResultIsDelayed(){
        FvsCampaignBattle b=new FvsCampaignBattle(FvsUnit.Faction.FREEDOM,FvsUnit.Role.DEFENSE);
        assertTrue(b.buy(FvsUnit.MOTH,0,1));
        b.trial.breaches=1;b.step(.05f);
        assertTrue(b.concluding());assertFalse(b.won);assertFalse(b.ended);
        assertTrue(b.trial.removeAt(0,1.5f,b.role));
        b.stars.add(new FvsCampaignBattle.Star(.4f,1));
        int before=b.wallet;assertTrue(b.collectAt(.4f,1.5f));assertEquals(before+25,b.wallet);
        for(int i=0;i<30;i++)b.step(.05f);
        assertFalse(b.ended);
        b.trial.breaches=0;
        for(int i=0;i<22;i++)b.step(.05f);
        assertTrue(b.ended);assertFalse(b.won);
    }
    @Test public void delayCountsOnlyValidSimulationSteps(){
        CvsFinishDelay delay=new CvsFinishDelay();
        delay.step(30);delay.step(Float.NaN);assertFalse(delay.ready());
        for(int i=0;i<25;i++)delay.step(.1f);
        assertTrue(delay.ready());
    }
}
