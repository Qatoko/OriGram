package org.telegram.ui.minigames;

/** Permanent, local upgrades. Stable IDs are persisted, never ordinals. */
enum CvsUpgrade {
    RESERVE("reserve","pvs_upgrade_reserve","pvs_upgrade_reserve_desc",1,25,60,100),
    RELOAD("reload","pvs_upgrade_reload","pvs_upgrade_reload_desc",2,40,80,120),
    ARMOR("armor","pvs_armor","pvs_armor_desc",4,90,160,240),
    THROTTLE("throttle","pvs_ability_throttle","pvs_ability_throttle_desc",2,50,90,140),
    BOOST("boost","pvs_boost","pvs_boost_desc",5,100,170,260),
    SHIELD("shield","pvs_shield","pvs_shield_desc",7,130,220,310),
    FREEZE("freeze","pvs_freeze","pvs_freeze_desc",10,150,250,375),
    BANDWIDTH("bandwidth","pvs_band","pvs_band_desc",1,35,65,100),
    SURGE("surge","pvs_surge","pvs_surge_desc",1,40,75,105),
    SILENCE("silence","pvs_silence","pvs_silence_desc",2,50,80,120);
    final CvsCampaign campaign;
    final String id,title,description;
    final int requiresLevel;
    private final int[] prices;
    CvsUpgrade(String id,String title,String description,int requiresLevel,int... prices){
        campaign=id.equals("surge")||id.equals("silence")||id.equals("bandwidth")?CvsCampaign.BOTS:CvsCampaign.CHATS;
        this.id=id;this.title=title;this.description=description;this.requiresLevel=requiresLevel;this.prices=prices;
    }
    boolean active(){return this==SURGE||this==SILENCE||this==THROTTLE||this==BOOST||this==SHIELD||this==FREEZE;}
    int maxRank(){return prices.length;}
    int price(int currentRank){return currentRank>=0&&currentRank<prices.length?prices[currentRank]:Integer.MAX_VALUE;}
    static CvsUpgrade fromId(String id){for(CvsUpgrade u:values())if(u.id.equals(id))return u;return null;}
}
