package org.telegram.ui.minigames;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Random;
import android.content.Context;

/** Story-only transaction boundary. The sandbox never calls this controller. */
final class CvsStoryProgress {
    private final int account;
    private final CvsCampaignStore store;
    private final Random random=new Random();
    CvsStoryProgress(int account){this(account,null);}
    CvsStoryProgress(int account,CvsRoute route){this.account=account;store=new CvsCampaignStore(account,route);}
    CvsCampaignProgress load(CvsCampaign campaign){return store.load(campaign);}
    // A previous release may have paid batteries before a new class was added to that level.
    private CvsCampaignProgress reconcile(CvsCampaignProgress p){
        HashSet<String> taken=new HashSet<>(p.classes.values());
        for(CvsRoster.Role role:CvsRoster.orderedRoles()){
            boolean earned=role==CvsRoster.Role.WRITER;
            for(CvsStoryLevel level:CvsStoryLevel.values()){
                if(level.number>p.completed)break;
                if(level.rewardClass.equals(role.name())){earned=true;break;}
            }
            if(!earned||p.classes.containsKey(role.name()))continue;
            String id=CvsRoster.pickCampaignIdentity(account,taken,random);
            if(id==null)return null;
            taken.add(id);p=p.unlock(Collections.singletonMap(role.name(),id));
        }
        return p;
    }
    CvsRoster.Fighter[] prepare(Context context,CvsStoryLevel level) {
        if(level==null)return null;
        if(!store.update(CvsCampaign.CHATS,current->{
            if(!level.available(current))return null;
            return reconcile(current);
        }))return null;
        CvsCampaignProgress progress=store.load(CvsCampaign.CHATS);
        if(!level.available(progress))return null;
        ArrayList<CvsRoster.Fighter> team=new ArrayList<>();
        for(CvsRoster.Role role:CvsRoster.orderedRoles()) {
            if(!level.includesClass(role.name()))continue;
            String id=progress.classes.get(role.name());
            if(id==null)return null;
            CvsRoster.Fighter fighter=CvsRoster.resolveCampaignFighter(context,account,role,id);
            if(fighter==null)return null;
            team.add(fighter);
        }
        // First levels have 1–3 classes; no random sandbox roles or filler cards.
        return team.isEmpty()?null:team.toArray(new CvsRoster.Fighter[0]);
    }

    /** Reconcile earned classes only, including the starter. */
    CvsRoster.Fighter[] collection(Context context) {
        if(!store.update(CvsCampaign.CHATS,current->{
            return reconcile(current);
        }))return null;
        CvsCampaignProgress progress=store.load(CvsCampaign.CHATS);
        if(progress==null)return null;
        ArrayList<CvsRoster.Fighter> result=new ArrayList<>();
        for(CvsRoster.Role role:CvsRoster.orderedRoles()) {
            String id=progress.classes.get(role.name());
            if(id==null)continue;
            CvsRoster.Fighter fighter=CvsRoster.resolveCampaignFighter(context,account,role,id);
            if(fighter==null)return null;
            result.add(fighter);
        }
        return result.toArray(new CvsRoster.Fighter[0]);
    }

    /** Free identity-only redraw, performed against the latest committed snapshot.
     * Exclude every assigned identity, including the old identity of this class. */
    boolean reroll(CvsRoster.Role role) {
        if(role==null)return false;
        return store.update(CvsCampaign.CHATS,current->{
            if(!current.classes.containsKey(role.name()))return null;
            String id=CvsRoster.pickCampaignIdentity(account,new HashSet<>(current.classes.values()),random);
            if(id==null)return null;
            return current.reroll(role.name(),id);
        });
    }

    boolean buy(CvsUpgrade upgrade,int expectedRank){
        if(upgrade==null)return false;
        return store.update(upgrade.campaign,current->current.buy(upgrade,expectedRank));
    }

    boolean settle(CvsLoot loot){
        return loot==null||store.update(loot.campaign,loot::settle);
    }
    boolean winRaid(int mission){
        if(mission<1||mission>CvsRaid.MISSIONS)return false;
        return store.update(CvsCampaign.BOTS,p->{
            if(mission>p.completed+1)return null;
            int index=Math.min(mission+1,CvsRaid.UNITS.length-1);
            return p.complete(mission,60+mission*15,Collections.singletonMap(CvsRaid.UNITS[index].name(),""));
        });
    }

    boolean win(CvsStoryLevel level) {
        if(level==null || !level.playable)return false;
        return store.update(CvsCampaign.CHATS,current->{
            if(level.number<=current.completed)return current;
            if(!level.available(current) || !current.classes.containsKey("WRITER"))return null;
            if(level.rewardClass.isEmpty()||current.classes.containsKey(level.rewardClass))
                return current.complete(level.number,level.batteries,Collections.emptyMap());
            String id=CvsRoster.pickCampaignIdentity(account,new HashSet<>(current.classes.values()),random);
            return id==null?null:current.complete(level.number,level.batteries,Collections.singletonMap(level.rewardClass,id));
        });
    }
}
