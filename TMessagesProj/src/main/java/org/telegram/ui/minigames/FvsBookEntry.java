package org.telegram.ui.minigames;

/** Book entries describe the current simulation, not unimplemented design abilities. */
final class FvsBookEntry {
    enum Symbol {
        HP, DAMAGE, DISTANCE, FLIGHT, LURE, SPLASH, HEAL, PRODUCE, WIFI, HASTE, WHEEL, CRUSH, BLAST, MUTE, SLOW, MARK, COVER, REPAIR;
        String key(){return "fvs_book_symbol_"+name().toLowerCase(java.util.Locale.ROOT);}
    }
    static String classKey(FvsUnit unit){
        switch(unit){
            case MOTH:case TROLL:return "fvs_book_class_decoy";
            case GLUTTON:return "fvs_book_class_heavy";
            case ISOLATOR:return "fvs_book_class_guard";
            case CONDUCTOR:case RELAY:return "fvs_book_class_producer";
            case REPAIR:return "fvs_book_class_support";
            case CENSOR:case CAPTCHA:case PAPERWORK:case REGULATOR:return "fvs_book_class_control";
            case OBSERVER:return "fvs_book_class_scout";
            case PARASITE:return "fvs_book_class_melee";
            default:return "fvs_book_class_ranged";
        }
    }
    static boolean showsDamage(FvsUnit unit,FvsUnit.Role role){
        return role!=FvsUnit.Role.ATTACK||(unit!=FvsUnit.CONDUCTOR&&unit!=FvsUnit.RELAY);
    }
    static Symbol[] abilities(FvsUnit unit,FvsUnit.Role role){
        switch(unit){
            case MOTH:return role==FvsUnit.Role.ATTACK?new Symbol[]{Symbol.LURE,Symbol.FLIGHT}:new Symbol[]{Symbol.LURE};
            case TROLL:return new Symbol[]{Symbol.LURE};
            case SPAMMER:case MULTIACCOUNT:case SHARD:return new Symbol[]{Symbol.SPLASH};
            case PARASITE:return new Symbol[]{Symbol.HEAL};
            case CONDUCTOR:case RELAY:return role==FvsUnit.Role.ATTACK?new Symbol[]{Symbol.WIFI}:new Symbol[]{Symbol.PRODUCE,Symbol.HASTE};
            case GLUTTON:return new Symbol[]{role==FvsUnit.Role.DEFENSE?Symbol.WHEEL:Symbol.CRUSH,Symbol.BLAST};
            case CENSOR:return new Symbol[]{Symbol.MUTE};
            case CAPTCHA:case PAPERWORK:case REGULATOR:return new Symbol[]{Symbol.SLOW};
            case OBSERVER:return new Symbol[]{Symbol.MARK};
            case ISOLATOR:return new Symbol[]{Symbol.COVER};
            case REPAIR:return new Symbol[]{Symbol.REPAIR};
            default:return new Symbol[0];
        }
    }
}
