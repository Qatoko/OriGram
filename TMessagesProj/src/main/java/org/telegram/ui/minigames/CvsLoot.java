package org.telegram.ui.minigames;

import java.util.Random;

/** One encounter slot per authored spawn. A miss consumes its slot too.
 * The five boss hitboxes share a single slot. Reinforcements have no slot. */
final class CvsLoot {
    static final int BOSS=60;
    static final float FLIGHT=1.30f;
    enum Tier {
        ORDINARY(5,1,1), SPECIAL(12,1,3), HEAVY(25,3,5), GIANT(60,5,10), BOSS(100,15,30);
        final int chance,min,max;
        Tier(int chance,int min,int max){this.chance=chance;this.min=min;this.max=max;}
        int roll(Random random){
            return random.nextInt(100)<chance?min+random.nextInt(max-min+1):0;
        }
    }
    static Tier tier(CvsBattleModel.EnemyKind kind){
        switch(kind){
            case MAX:return Tier.BOSS;
            case GIANT:return Tier.GIANT;
            case PREMIUM:case CHANNEL:case AD:return Tier.HEAVY;
            case SPAM:return Tier.ORDINARY;
            default:return Tier.SPECIAL;
        }
    }
    static Tier tier(CvsBattleModel.Kind role){
        int value=role.price+role.hp/2;
        if(role==CvsBattleModel.Kind.MODERATOR||role==CvsBattleModel.Kind.MEDIC)value+=40;
        return value>=230?Tier.HEAVY:value>=150?Tier.SPECIAL:Tier.ORDINARY;
    }
    static final class Drop {
        float lane,col,age;
        int amount;
    }
    final CvsCampaign campaign;
    final int level;
    private final Random random=new Random();
    private final long prior;
    private long rolled;
    final Drop[] drops=new Drop[BOSS+1];
    int balance;
    private int flying;
    private boolean dropSound;
    private float dropPan;
    private int dropCount;
    float pulse;
    CvsLoot(CvsCampaignProgress p,int level){
        campaign=p.campaign;this.level=level;balance=p.balance;
        prior=p.claims.getOrDefault(level,0L);
        for(int i=0;i<drops.length;i++)drops[i]=new Drop();
    }
    void defeat(int id,Tier tier,float lane,float col){
        if(id<0||id>BOSS||((prior|rolled)&(1L<<id))!=0)return;
        rolled|=1L<<id;
        Drop d=drops[id];
        d.amount=tier.roll(random);
        if(d.amount==0)return;
        d.lane=lane;d.col=col;flying++;
        if(!dropSound){dropPan=0;dropCount=0;}
        dropPan+=campaign==CvsCampaign.BOTS?CvsSoundEvents.lanePan(lane):CvsSoundEvents.boardPan(col,lane);
        dropCount++;dropSound=true;
    }
    // Coalesce several drops in the same frame; never announce a failed roll.
    boolean takeDropSound(){boolean value=dropSound;dropSound=false;return value;}
    float dropPan(){return dropCount==0?0:dropPan/dropCount;}
    boolean flying(){return flying>0;}
    boolean step(float dt){
        pulse=Math.max(0,pulse-dt*3);
        if(!flying())return false;
        int before=flying;
        for(Drop d:drops){
            if(d.amount==0||d.age>=FLIGHT)continue;
            d.age+=dt;
            if(d.age>=FLIGHT){
                balance=Math.min(CvsCampaignProgress.MAX_BALANCE,balance+d.amount);
                flying--;pulse=1;
            }
        }
        return before!=flying;
    }
    // Merge against the latest snapshot on pause, exit or result, including airborne drops.
    CvsCampaignProgress settle(CvsCampaignProgress p){
        if(p.campaign!=campaign||level<1||level>p.completed+1)return null;
        long fresh=rolled&~p.claims.getOrDefault(level,0L);
        if(fresh==0)return p;
        int reward=0;
        for(int i=0;i<drops.length;i++)if((fresh&(1L<<i))!=0)reward+=drops[i].amount;
        return p.collect(level,fresh,reward);
    }
}
