package org.telegram.ui.minigames;

import android.content.Context;
import android.content.SharedPreferences;

/** Separate local balances per Telegram account and faction. */
final class FvsWalletStore {
    private static final int CAP=999999;
    private final SharedPreferences prefs;
    private final String prefix;
    FvsWalletStore(Context context,int account){
        prefs=context.getSharedPreferences("origram_fvs_wallet_v1",Context.MODE_PRIVATE);
        prefix="account_"+account+"_";
    }
    int balance(FvsCurrency currency){return Math.max(0,Math.min(CAP,prefs.getInt(prefix+currency.id,0)));}
    int wins(){return Math.max(0,prefs.getInt(prefix+"wins",0));}
    int losses(){return Math.max(0,prefs.getInt(prefix+"losses",0));}
    /** Store outcome and its currency in the same commit, including zero-loot battles. */
    int recordResult(FvsCurrency currency,int amount,boolean won){
        int before=balance(currency),accepted=Math.max(0,Math.min(CAP-before,amount));
        int count=won?wins():losses();
        SharedPreferences.Editor edit=prefs.edit().putInt(prefix+(won?"wins":"losses"),
                count==Integer.MAX_VALUE?count:count+1);
        if(accepted>0)edit.putInt(prefix+currency.id,before+accepted);
        return edit.commit()?accepted:-1;
    }
    int credit(FvsCurrency currency,int amount){
        int before=balance(currency),accepted=Math.max(0,Math.min(CAP-before,amount));
        if(accepted==0)return 0;
        // A result is awarded once by its host; a failed write is not reported as saved.
        return prefs.edit().putInt(prefix+currency.id,before+accepted).commit()?accepted:-1;
    }
}
