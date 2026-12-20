package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsLoadoutTest {
    @Test public void chosenOrderAndMembershipArePreserved(){
        FvsUnit[] source={FvsUnit.GLUTTON,FvsUnit.CONDUCTOR};
        FvsCampaignBattle b=new FvsCampaignBattle(FvsUnit.Faction.FREEDOM,FvsUnit.Role.DEFENSE,source);
        source[0]=FvsUnit.TROLL;
        assertArrayEquals(new FvsUnit[]{FvsUnit.GLUTTON,FvsUnit.CONDUCTOR},b.deck);
        assertFalse(b.canBuy(FvsUnit.SPAMMER));assertTrue(b.canBuy(FvsUnit.CONDUCTOR));
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsDuplicate(){
        FvsCampaignBattle.validateDeck(FvsUnit.Faction.FREEDOM,new FvsUnit[]{FvsUnit.MOTH,FvsUnit.MOTH});
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsOtherFaction(){
        FvsCampaignBattle.validateDeck(FvsUnit.Faction.FREEDOM,new FvsUnit[]{FvsUnit.CENSOR});
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsEmpty(){
        FvsCampaignBattle.validateDeck(FvsUnit.Faction.FREEDOM,new FvsUnit[0]);
    }
}
