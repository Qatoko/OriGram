package org.telegram.ui.minigames;
import org.telegram.messenger.OriGramMusicCatalog.Song;
/** Current battle intensity and shared track ranking. */
final class FvsMusicPolicy {
    private FvsMusicPolicy(){}
    static int pressure(FvsCampaignBattle battle){
        int count=0;
        for(FvsTrial.Actor a:battle.trial.actors){
            if(!a.alive()||a.role==battle.role)continue;
            if(battle.role==FvsUnit.Role.DEFENSE&&a.x<2f)return 2;
            count++;
        }
        if(count>=8)return 2;
        return count>=4||battle.wave>=FvsCampaignBattle.WAVES?1:0;
    }
    static int rank(Song s,String list,int energy,Song previous){
        int score=s.in(list)?0:s.in("battle")?20:30;
        if(s==previous)return 50;
        if(previous!=null&&!s.family.isEmpty()&&s.family.equals(previous.family)&&s.energy==energy)return score-1;
        return score+Math.abs(s.energy-energy);
    }
}
