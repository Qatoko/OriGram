package org.telegram.ui.minigames;

/** Integer-only, loss-making in either direction; no rounding arbitrage. */
final class FvsExchange {
    static final int FEE=20, CAP=999999;
    private FvsExchange(){}
    static int receive(int amount){return amount<=0?0:(int)((long)amount*(100-FEE)/100);}
    static int maximum(int source,int target){
        long room=Math.max(0,CAP-(long)Math.max(0,target));
        if(room==0)return 0;
        return (int)Math.min(Math.max(0,source),(100*(room+1)-1)/(100-FEE));
    }
    static boolean valid(int source,int target,int amount){
        return amount>0&&amount<=maximum(source,target)&&receive(amount)>0;
    }
}
