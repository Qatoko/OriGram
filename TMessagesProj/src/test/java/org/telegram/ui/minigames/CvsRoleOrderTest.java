package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.ArrayList;
import java.util.HashSet;

public class CvsRoleOrderTest {
    @Test public void starterThenStoryRewardsThenRemainingRoles(){
        ArrayList<CvsRoster.Role> order=CvsRoster.orderedRoles();
        assertEquals(CvsRoster.Role.WRITER,order.get(0));
        int index=1;
        HashSet<CvsRoster.Role> seen=new HashSet<>();
        seen.add(CvsRoster.Role.WRITER);
        for(CvsStoryLevel level:CvsStoryLevel.values()){
            if(level.rewardClass==null||level.rewardClass.isEmpty())continue;
            CvsRoster.Role role=CvsRoster.Role.valueOf(level.rewardClass);
            if(seen.add(role))assertEquals(role,order.get(index++));
        }
        assertEquals(CvsRoster.Role.values().length,order.size());
        assertEquals(order.size(),new HashSet<>(order).size());
    }
    @Test public void sortingRetainsIdentity(){
        ArrayList<CvsRoster.Fighter> fighters=new ArrayList<>();
        CvsRoster.Fighter admin=new CvsRoster.Fighter("A",CvsRoster.Role.ADMIN,null,false);
        CvsRoster.Fighter writer=new CvsRoster.Fighter("W",CvsRoster.Role.WRITER,null,false);
        CvsRoster.Fighter blogger=new CvsRoster.Fighter("B",CvsRoster.Role.BLOGGER,null,false);
        fighters.add(admin);fighters.add(writer);fighters.add(blogger);
        CvsRoster.sortByUnlockOrder(fighters);
        assertSame(writer,fighters.get(0));assertSame(blogger,fighters.get(1));assertSame(admin,fighters.get(2));
    }
}
