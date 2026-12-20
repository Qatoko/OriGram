package org.telegram.ui.minigames;

import org.junit.Test;
import org.telegram.messenger.OriGramMusicCatalog;
import org.telegram.messenger.OriGramMusicCatalog.Song;
import static org.junit.Assert.*;

public class CvsScoreTest {
    @Test public void captionsAndCuts(){
        assertEquals(52,OriGramMusicCatalog.ALL.size());
        for(Song song:OriGramMusicCatalog.ALL){
            assertSame(song,OriGramMusicCatalog.find(song.id));
            assertSame(song,OriGramMusicCatalog.match(song.caption(),song.bytes));
            assertNull(OriGramMusicCatalog.match(song.caption(),song.bytes+1));
            assertNull(OriGramMusicCatalog.match(song.caption().replace(song.sha256,"bad"),song.bytes));
            assertTrue(song.boundary(1000)>=1000);
        }
        for(String list:OriGramMusicCatalog.LISTS){
            int count=0;
            for(Song song:OriGramMusicCatalog.ALL)if(song.in(list))count++;
            assertTrue(list,count>=2);
        }
    }
    @Test public void newBattleThreatChangesWithEnemyPosition(){
        FvsCampaignBattle b=new FvsCampaignBattle(FvsUnit.Faction.FREEDOM,FvsUnit.Role.DEFENSE);
        assertEquals(0,FvsMusicPolicy.pressure(b));
        FvsUnit enemy=FvsTrial.roster(FvsUnit.Faction.SAFETY)[0];
        assertTrue(b.trial.spawn(enemy,FvsUnit.Role.ATTACK,0,FvsTrial.COLS-1));
        assertEquals(0,FvsMusicPolicy.pressure(b));
        b.trial.actors.get(0).x=1;
        assertEquals(2,FvsMusicPolicy.pressure(b));
    }
    @Test public void variationsArePreferredWithoutRepeatingTheCurrentRecording(){
        int members=0;
        for(Song old:OriGramMusicCatalog.ALL)if(!old.family.isEmpty()){
            members++;
            Song partner=null;
            for(Song s:OriGramMusicCatalog.ALL)
                if(old!=s&&old.family.equals(s.family))partner=s;
            assertNotNull(partner);
            for(String list:OriGramMusicCatalog.LISTS)if(old.in(list)&&partner.in(list)){
                int rank=FvsMusicPolicy.rank(partner,list,partner.energy,old);
                assertTrue(rank<FvsMusicPolicy.rank(old,list,partner.energy,old));
                assertTrue(rank<0);
            }
        }
        assertEquals(14,members);
    }
}
