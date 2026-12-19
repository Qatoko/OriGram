package org.telegram.ui.minigames;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Immutable local progress. Class identifiers are stable names, never enum ordinals.
 * Chat assignments are IDs only; bot unlocks have no peer identity. */
final class CvsCampaignProgress {
    static final int MAX_LEVEL=1000, MAX_COINS=1000000000, MAX_CLASSES=64;
    final CvsCampaign campaign;
    final int completed, coins;
    final Map<String,String> classes;
    final Map<String,Integer> upgrades;

    CvsCampaignProgress(CvsCampaign campaign,int completed,int coins,Map<String,String> classes) {
        this(campaign,completed,coins,classes,Collections.emptyMap());
    }
    CvsCampaignProgress(CvsCampaign campaign,int completed,int coins,Map<String,String> classes,Map<String,Integer> upgrades) {
        if(campaign==null || completed<0 || completed>MAX_LEVEL || coins<0 || coins>MAX_COINS
                || classes==null || classes.size()>MAX_CLASSES)throw new IllegalArgumentException("Invalid progress");
        LinkedHashMap<String,String> copy=new LinkedHashMap<>();
        for(Map.Entry<String,String> e:classes.entrySet()) {
            if(!validClass(e.getKey()) || !validAssignment(campaign,e.getValue())
                    || (campaign==CvsCampaign.CHATS && copy.containsValue(e.getValue())))
                throw new IllegalArgumentException("Invalid class assignment");
            copy.put(e.getKey(),e.getValue());
        }
        this.campaign=campaign;this.completed=completed;this.coins=coins;
        this.classes=Collections.unmodifiableMap(copy);
        if(upgrades==null||upgrades.size()>64)throw new IllegalArgumentException("Invalid upgrades");
        LinkedHashMap<String,Integer> bought=new LinkedHashMap<>();
        for(Map.Entry<String,Integer> e:upgrades.entrySet()){
            CvsUpgrade upgrade=CvsUpgrade.fromId(e.getKey());
            Integer rank=e.getValue();
            if(upgrade==null||upgrade.campaign!=campaign||rank==null||rank<1||rank>upgrade.maxRank()
                    ||completed<upgrade.requiresLevel)throw new IllegalArgumentException("Invalid upgrade");
            bought.put(e.getKey(),rank);
        }
        this.upgrades=Collections.unmodifiableMap(bought);
    }
    static CvsCampaignProgress empty(CvsCampaign campaign) {
        return new CvsCampaignProgress(campaign,0,0,Collections.emptyMap());
    }
    static boolean validClass(String name) {
        return name!=null && name.matches("[A-Z][A-Z0-9_]{0,47}");
    }
    static boolean validAssignment(CvsCampaign campaign,String identity) {
        if(identity==null)return false;
        if(campaign==CvsCampaign.BOTS)return identity.isEmpty();
        if(identity.length()>32)return false;
        try {
            if(identity.startsWith("cat:")) {
                int n=Integer.parseInt(identity.substring(4));
                return n>0 && n<=1000 && identity.equals("cat:"+n);
            }
            if(identity.startsWith("peer:")) {
                long n=Long.parseLong(identity.substring(5));
                return n!=0 && n!=Long.MIN_VALUE && identity.equals("peer:"+n);
            }
        } catch(NumberFormatException ignored) {}
        return false;
    }

    /** Grant initial classes or newly unlocked classes, never reroll existing ones. */
    CvsCampaignProgress unlock(Map<String,String> grants) {
        if(grants==null)throw new IllegalArgumentException("grants");
        LinkedHashMap<String,String> next=new LinkedHashMap<>(classes);
        for(Map.Entry<String,String> e:grants.entrySet()) {
            if(!validClass(e.getKey()) || !validAssignment(campaign,e.getValue()))throw new IllegalArgumentException("grant");
            if(!next.containsKey(e.getKey()))next.put(e.getKey(),e.getValue());
        }
        return next.equals(classes)?this:new CvsCampaignProgress(campaign,completed,coins,next,upgrades);
    }

    /** Campaign levels are sequential; replay cannot pay or unlock a second time.
     * The level controller supplies its fixed reward and new-class assignments. */
    CvsCampaignProgress complete(int level,int reward,Map<String,String> grants) {
        if(level<=0 || level>MAX_LEVEL || reward<0 || reward>MAX_COINS)throw new IllegalArgumentException("level/reward");
        if(level<=completed)return this;
        if(level!=completed+1)throw new IllegalArgumentException("Level not unlocked");
        CvsCampaignProgress granted=unlock(grants);
        int balance=(int)Math.min(MAX_COINS,(long)coins+reward);
        return new CvsCampaignProgress(campaign,level,balance,granted.classes,granted.upgrades);
    }

    int rank(CvsUpgrade upgrade){return upgrades.getOrDefault(upgrade.id,0);}
    boolean canBuy(CvsUpgrade upgrade){
        return upgrade!=null&&upgrade.campaign==campaign&&completed>=upgrade.requiresLevel
                &&rank(upgrade)<upgrade.maxRank()&&coins>=upgrade.price(rank(upgrade));
    }
    /** The caller supplies the rank it actually saw; a repeated/stale tap cannot buy another rank. */
    CvsCampaignProgress buy(CvsUpgrade upgrade,int expectedRank){
        if(!canBuy(upgrade)||rank(upgrade)!=expectedRank)return null;
        LinkedHashMap<String,Integer> next=new LinkedHashMap<>(upgrades);
        next.put(upgrade.id,expectedRank+1);
        return new CvsCampaignProgress(campaign,completed,coins-upgrade.price(expectedRank),classes,next);
    }
    CvsCampaignProgress reroll(String role,String identity) {
        if(campaign!=CvsCampaign.CHATS || !classes.containsKey(role) || !validAssignment(campaign,identity))
            throw new IllegalArgumentException("Invalid reroll");
        if(identity.equals(classes.get(role)))return this;
        if(classes.containsValue(identity))throw new IllegalArgumentException("Identity already assigned");
        LinkedHashMap<String,String> next=new LinkedHashMap<>(classes);
        next.put(role,identity);
        return new CvsCampaignProgress(campaign,completed,coins,next,upgrades);
    }
}
