package org.telegram.ui.minigames;

import android.content.SharedPreferences;
import org.json.JSONObject;
import org.json.JSONException;
import org.telegram.messenger.UserConfig;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** Account-local snapshots. UserConfig.clearConfig clears these preferences on logout.
 * No cloud sync, peer names, photos or messages. A corrupt/unknown schema is not overwritten.
 * Call on the UI thread, not in the frame loop; updates are small synchronous commits. */
final class CvsCampaignStore {
    private static final String PREFIX="origram_pvs_progress_";
    private static final int SCHEMA=3;
    private static final Object LOCK=new Object();
    private final int account;
    private final CvsRoute route;
    private final long owner;
    interface Change { CvsCampaignProgress apply(CvsCampaignProgress current); }

    CvsCampaignStore(int account) { this(account,null); }
    CvsCampaignStore(int account,CvsRoute route) {
        this.account=account;this.route=route;
        owner=CvsRoster.accountValid(account)?UserConfig.getInstance(account).getClientUserId():0;
    }
    private boolean valid() {
        return owner>0 && CvsRoster.accountValid(account)
                && UserConfig.getInstance(account).getClientUserId()==owner;
    }
    private SharedPreferences prefs() { return UserConfig.getInstance(account).getPreferences(); }
    private String key(CvsCampaign campaign) { return PREFIX+(route==null?campaign.id:route.keySuffix(campaign)); }

    /** Null denotes unavailable, invalid or newer data, never an empty save. */
    CvsCampaignProgress load(CvsCampaign campaign) {
        synchronized(LOCK) {
            if(campaign==null || !valid())return null;
            return read(campaign);
        }
    }
    private CvsCampaignProgress read(CvsCampaign campaign) {
        try {
            return decode(campaign,owner,prefs().getString(key(campaign),null));
        } catch(RuntimeException ignored){return null;}
    }
    static CvsCampaignProgress decode(CvsCampaign campaign,long owner,String encoded){
        try {
            if(encoded==null)return CvsCampaignProgress.empty(campaign);
            if(encoded.length()>16384)return null;
            JSONObject json=new JSONObject(encoded);
            int schema=json.getInt("schema");
            if((schema<1||schema>SCHEMA) || json.getLong("owner")!=owner
                    || !campaign.id.equals(json.getString("campaign")))return null;
            JSONObject values=json.getJSONObject("classes");
            if(values.length()>CvsCampaignProgress.MAX_CLASSES)return null;
            Map<String,String> classes=new LinkedHashMap<>();
            Iterator<String> keys=values.keys();
            while(keys.hasNext()) {
                String role=keys.next();
                Object value=values.get(role);
                if(!(value instanceof String))return null;
                classes.put(role,(String)value);
            }
            Map<String,Integer> upgrades=new LinkedHashMap<>();
            if(schema>=2){
                JSONObject bought=json.getJSONObject("upgrades");
                if(bought.length()>64)return null;
                Iterator<String> ids=bought.keys();
                while(ids.hasNext()){
                    String id=ids.next();Object rank=bought.get(id);
                    if(!(rank instanceof Integer))return null;
                    upgrades.put(id,(Integer)rank);
                }
            }
            Map<Integer,Long> claims=new LinkedHashMap<>();
            if(schema>=3){
                JSONObject seen=json.getJSONObject("claims");
                Iterator<String> slots=seen.keys();
                while(slots.hasNext()){
                    String level=slots.next();
                    claims.put(Integer.parseInt(level),Long.parseLong(seen.getString(level),16));
                }
            }
            int balance=json.getInt(schema<3?"coins":campaign.wallet());
            return new CvsCampaignProgress(campaign,json.getInt("completed"),balance,classes,upgrades,claims);
        } catch(JSONException | RuntimeException ignored) { return null; }
    }

    /** Update from the latest snapshot, not an old screen copy. */
    boolean update(CvsCampaign campaign,Change change) {
        synchronized(LOCK) {
            if(campaign==null || change==null || !valid())return false;
            CvsCampaignProgress current=read(campaign);
            if(current==null)return false;
            try {
                CvsCampaignProgress next=change.apply(current);
                if(next==null || next.campaign!=campaign || !valid())return false;
                if(next==current)return true;
                return prefs().edit().putString(key(campaign),encode(next,owner)).commit();
            } catch(JSONException | RuntimeException ignored) { return false; }
        }
    }

    static String encode(CvsCampaignProgress next,long owner) throws JSONException {
        CvsCampaign campaign=next.campaign;
        JSONObject json=new JSONObject();
        json.put("schema",SCHEMA);json.put("owner",owner);json.put("campaign",campaign.id);
        json.put("completed",next.completed);json.put(campaign.wallet(),next.balance);
        JSONObject claims=new JSONObject();
        for(Map.Entry<Integer,Long> e:next.claims.entrySet())
            claims.put(e.getKey().toString(),Long.toHexString(e.getValue()));
        json.put("claims",claims);
        JSONObject classes=new JSONObject();
        for(Map.Entry<String,String> e:next.classes.entrySet())classes.put(e.getKey(),e.getValue());
        json.put("classes",classes);
        JSONObject upgrades=new JSONObject();
        for(Map.Entry<String,Integer> e:next.upgrades.entrySet())upgrades.put(e.getKey(),e.getValue());
        json.put("upgrades",upgrades);
        return json.toString();
    }

    /** Explicit reset of only the chosen campaign. UI must confirm before calling. */
    boolean reset(CvsCampaign campaign) {
        synchronized(LOCK) {
            return campaign!=null && valid() && prefs().edit().remove(key(campaign)).commit();
        }
    }
}
