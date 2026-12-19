package org.telegram.ui.minigames;

/** Permanent, local upgrades. Stable IDs are persisted, never ordinals. */
enum CvsUpgrade {
    RESERVE("reserve","pvs_upgrade_reserve","pvs_upgrade_reserve_desc",1,25,60,100),
    RELOAD("reload","pvs_upgrade_reload","pvs_upgrade_reload_desc",2,40,80,120),
    THROTTLE("throttle","pvs_ability_throttle","pvs_ability_throttle_desc",2,50,90,140);
    final CvsCampaign campaign=CvsCampaign.CHATS;
    final String id,title,description;
    final int requiresLevel;
    private final int[] prices;
    CvsUpgrade(String id,String title,String description,int requiresLevel,int... prices){
        this.id=id;this.title=title;this.description=description;this.requiresLevel=requiresLevel;this.prices=prices;
    }
    boolean active(){return this==THROTTLE;}
    int maxRank(){return prices.length;}
    int price(int currentRank){return currentRank>=0&&currentRank<prices.length?prices[currentRank]:Integer.MAX_VALUE;}
    static CvsUpgrade fromId(String id){for(CvsUpgrade u:values())if(u.id.equals(id))return u;return null;}
}
