package org.telegram.ui.minigames;

import android.content.Context;
import android.content.SharedPreferences;

/** Separate local balances per Telegram account and faction. */
final class FvsWalletStore {
    private static final int CAP=FvsExchange.CAP;
    private final SharedPreferences prefs;
    private final String prefix;
    FvsWalletStore(Context context,int account){
        prefs=context.getSharedPreferences("origram_fvs_wallet_v1",Context.MODE_PRIVATE);
        prefix="account_"+account+"_";
    }
    int balance(FvsCurrency currency){return Math.max(0,Math.min(CAP,prefs.getInt(prefix+currency.id,0)));}
    // Seeds are earned by unique campaign objectives; independent of exchange balances.
    private String markPrefix(){return prefix+"level_marks_";}
    int levelMarks(String levelId){
        if(!FvsLevelMarks.validId(levelId))return 0;
        return prefs.getInt(markPrefix()+levelId,0)&FvsLevelMarks.ALL;
    }
    int earnedSeeds(){
        synchronized(prefs){
            int sum=0;String start=markPrefix();
            for(java.util.Map.Entry<String,?> entry:prefs.getAll().entrySet()){
                if(entry.getKey().startsWith(start)&&entry.getValue() instanceof Integer)
                    sum+=FvsLevelMarks.count((Integer)entry.getValue());
            }
            return sum;
        }
    }
    /** Not called by pilot battles: only the future level-result evaluator may award marks. */
    int recordLevelMarks(String levelId,int earned){
        if(!FvsLevelMarks.validId(levelId)||(earned&~FvsLevelMarks.ALL)!=0)return -1;
        synchronized(prefs){
            int before=levelMarks(levelId),after=FvsLevelMarks.merge(before,earned);
            if(before==after)return 0;
            String key=markPrefix()+levelId;
            if(prefs.edit().putInt(key,after).commit())return FvsLevelMarks.added(before,earned);
            prefs.edit().putInt(key,before).commit();
            return -1;
        }
    }
    int upgradeLevel(FvsCurrency currency,FvsUnit.Role role,FvsRoomUpgrade.Kind kind){
        return FvsRoomUpgrade.level(prefs.getInt(prefix+FvsRoomUpgrade.key(currency,role,kind),0));
    }
    boolean upgrade(FvsCurrency currency,FvsUnit.Role role,FvsRoomUpgrade.Kind kind,int expected){
        synchronized(prefs){
            int level=upgradeLevel(currency,role,kind),price=FvsRoomUpgrade.price(level),before=balance(currency);
            if(level!=expected||price<=0||before<price)return false;
            String key=prefix+FvsRoomUpgrade.key(currency,role,kind);
            if(prefs.edit().putInt(prefix+currency.id,before-price).putInt(key,level+1).commit())return true;
            prefs.edit().putInt(prefix+currency.id,before).putInt(key,level).commit();
            return false;
        }
    }
    int wins(){return Math.max(0,prefs.getInt(prefix+"wins",0));}
    int losses(){return Math.max(0,prefs.getInt(prefix+"losses",0));}
    /** Store outcome and its currency in the same commit, including zero-loot battles. */
    int recordResult(FvsCurrency currency,int amount,boolean won){
        synchronized(prefs){
        int before=balance(currency),accepted=Math.max(0,Math.min(CAP-before,amount));
        int count=won?wins():losses();
        SharedPreferences.Editor edit=prefs.edit().putInt(prefix+(won?"wins":"losses"),
                count==Integer.MAX_VALUE?count:count+1);
        if(accepted>0)edit.putInt(prefix+currency.id,before+accepted);
        return edit.commit()?accepted:-1;
        }
    }
    /** Both balances are written together. All wallet operations share the prefs lock. */
    boolean exchange(FvsCurrency from,int amount){
        synchronized(prefs){
            FvsCurrency to=from==FvsCurrency.KEYS?FvsCurrency.EYES:FvsCurrency.KEYS;
            int a=balance(from),b=balance(to);
            if(!FvsExchange.valid(a,b,amount))return false;
            if(prefs.edit().putInt(prefix+from.id,a-amount).putInt(prefix+to.id,b+FvsExchange.receive(amount)).commit())return true;
            // SharedPreferences can update memory even on a failed disk write.
            prefs.edit().putInt(prefix+from.id,a).putInt(prefix+to.id,b).commit();
            return false;
        }
    }
    int credit(FvsCurrency currency,int amount){
        synchronized(prefs){
        int before=balance(currency),accepted=Math.max(0,Math.min(CAP-before,amount));
        if(accepted==0)return 0;
        // A result is awarded once by its host; a failed write is not reported as saved.
        return prefs.edit().putInt(prefix+currency.id,before+accepted).commit()?accepted:-1;
        }
    }
}
