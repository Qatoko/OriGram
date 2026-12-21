package org.telegram.ui.minigames;

/** Catalog features describe the current simulation, not speculative rig abilities. */
final class FvsBookProfile {
    enum Feature {
        DECOY, SPLASH, LEECH, STARS, WIFI, WHEEL, CRUSH, BLAST, MUTE, SLOW, MARK, COVER, REPAIR;
        String key(){return "fvs_book_feature_"+name().toLowerCase(java.util.Locale.ROOT);}
    }
    private FvsBookProfile(){}
    static Feature[] features(FvsUnit unit,FvsUnit.Role role){
        switch(unit){
            case MOTH:case TROLL:return new Feature[]{Feature.DECOY};
            case SPAMMER:case MULTIACCOUNT:case SHARD:return new Feature[]{Feature.SPLASH};
            case PARASITE:return new Feature[]{Feature.LEECH};
            case CONDUCTOR:case RELAY:return new Feature[]{role==FvsUnit.Role.DEFENSE?Feature.STARS:Feature.WIFI};
            case GLUTTON:return new Feature[]{role==FvsUnit.Role.DEFENSE?Feature.WHEEL:Feature.CRUSH,Feature.BLAST};
            case CENSOR:return new Feature[]{Feature.MUTE};
            case CAPTCHA:case PAPERWORK:case REGULATOR:return new Feature[]{Feature.SLOW};
            case OBSERVER:return new Feature[]{Feature.MARK};
            case ISOLATOR:return new Feature[]{Feature.COVER};
            case REPAIR:return new Feature[]{Feature.REPAIR};
            default:return new Feature[0];
        }
    }
    static boolean producer(FvsUnit unit){return unit==FvsUnit.CONDUCTOR||unit==FvsUnit.RELAY;}
    static boolean showsDamage(FvsUnit unit,FvsUnit.Role role){return !(producer(unit)&&role==FvsUnit.Role.ATTACK);}
}
