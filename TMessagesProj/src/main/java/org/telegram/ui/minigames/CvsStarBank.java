package org.telegram.ui.minigames;

/** A single voluntary investment. Principal and matured payout are distinct,
 * and a full wallet never destroys the unclaimed payout. */
final class CvsStarBank {
    static final int DEPOSIT=25, CAPACITY=1000;
    static final float DURATION=30f;
    private int principal,payout;
    private float remaining,burst;
    float burst(){return burst;}
    // Transfer a single 25-star token into the field, never straight into the wallet.
    boolean releaseStar(){if(payout<DEPOSIT)return false;payout-=DEPOSIT;return true;}
    int principal(){return principal;}
    int payout(){return payout;}
    float remaining(){return remaining;}
    boolean processing(){return remaining>0;}
    boolean ready(){return payout>0;}
    boolean canDeposit(int balance){return !processing()&&!ready()&&balance>=DEPOSIT&&principal<=CAPACITY-DEPOSIT;}
    boolean canStart(){return !processing()&&!ready()&&principal>=DEPOSIT;}
    boolean canClaim(int balance){return ready()&&balance<CvsBattleModel.MAX_STARS;}
    int deposit(int balance){
        if(!canDeposit(balance))return 0;
        principal+=DEPOSIT;return DEPOSIT;
    }
    boolean start(){
        if(!canStart())return false;
        remaining=DURATION;return true;
    }
    void step(float dt){
        if(!Float.isFinite(dt)||dt<=0)return;
        burst=Math.max(0,burst-dt);
        if(!processing())return;
        remaining=Math.max(0,remaining-dt);
        if(remaining<=.0001f){remaining=0;payout=principal*2;principal=0;burst=1.2f;}
    }
    int claim(int balance){
        if(!canClaim(balance))return 0;
        int transfer=Math.min(payout,CvsBattleModel.MAX_STARS-balance);
        payout-=transfer;return transfer;
    }
}
