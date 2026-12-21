package org.telegram.ui.minigames;

/** New army identity, independent of legacy chats/bots and contact portraits.
 * These are design specifications; no legacy combat class is assigned here. */
enum FvsUnit {
    MOTH("moth",Faction.FREEDOM,Movement.FLY,Ability.LURE,Ability.DECOY_FLIGHT),
    SPAMMER("spammer",Faction.FREEDOM,Movement.WALK,Ability.BURST,Ability.SCATTER),
    TROLL("troll",Faction.FREEDOM,Movement.WALK,Ability.TAUNT,Ability.PROVOKE),
    PARASITE("parasite",Faction.FREEDOM,Movement.CRAWL,Ability.LATCH,Ability.LEECH),
    MULTIACCOUNT("multiaccount",Faction.FREEDOM,Movement.HOP,Ability.CLONE_GUARD,Ability.CLONE_ADVANCE),
    CONDUCTOR("conductor",Faction.FREEDOM,Movement.ROLL,Ability.STAR_WEAVE,Ability.WIFI_SPOOL),
    GLUTTON("glutton",Faction.FREEDOM,Movement.ROLL,Ability.ROLLING_WHEEL,Ability.CRUSH),
    SHARD("shard",Faction.FREEDOM,Movement.SKITTER,Ability.SHARD_VOLLEY,Ability.SHATTER),
    CENSOR("censor",Faction.SAFETY,Movement.TREAD,Ability.MUTE_FIELD,Ability.MUTE_STRIKE),
    CAPTCHA("captcha",Faction.SAFETY,Movement.HOVER,Ability.CHECKPOINT,Ability.VERIFY),
    OBSERVER("observer",Faction.SAFETY,Movement.HOVER,Ability.REVEAL,Ability.MARK),
    PAPERWORK("paperwork",Faction.SAFETY,Movement.MARCH,Ability.PAPER_SNARE,Ability.PAPER_BARRAGE),
    ISOLATOR("isolator",Faction.SAFETY,Movement.MARCH,Ability.BARRIER,Ability.ESCORT),
    REGULATOR("regulator",Faction.SAFETY,Movement.GLIDE,Ability.SLOW_ZONE,Ability.RATE_LIMIT),
    RELAY("relay",Faction.SAFETY,Movement.TELESCOPE,Ability.STAR_RELAY,Ability.WIFI_TOWER),
    REPAIR("repair",Faction.SAFETY,Movement.TRACK,Ability.REPAIR_STATION,Ability.REPAIR_ESCORT);
    enum Faction { FREEDOM, SAFETY }
    enum Role { DEFENSE, ATTACK }
    enum Movement { STATIONARY, FLY, WALK, CRAWL, HOP, ROLL, WADDLE, SKITTER, TREAD, HOVER, MARCH, GLIDE, TELESCOPE, TRACK }
    enum Ability { LURE, DECOY_FLIGHT, BURST, SCATTER, TAUNT, PROVOKE, LATCH, LEECH, CLONE_GUARD, CLONE_ADVANCE, STAR_WEAVE, WIFI_SPOOL, SWALLOW, DEVOUR, SHARD_VOLLEY, SHATTER, MUTE_FIELD, MUTE_STRIKE, CHECKPOINT, VERIFY, REVEAL, MARK, PAPER_SNARE, PAPER_BARRAGE, BARRIER, ESCORT, SLOW_ZONE, RATE_LIMIT, STAR_RELAY, WIFI_TOWER, REPAIR_STATION, REPAIR_ESCORT, ROLLING_WHEEL, CRUSH }
    static final class Form {
        final Role role;
        final Movement movement;
        final Ability ability;
        Form(Role role,Movement movement,Ability ability){this.role=role;this.movement=movement;this.ability=ability;}
    }
    final String id;
    final Faction faction;
    final Form defense,attack;
    FvsUnit(String id,Faction faction,Movement movement,Ability defense,Ability attack){
        this.id=id;this.faction=faction;
        this.defense=new Form(Role.DEFENSE,Movement.STATIONARY,defense);
        this.attack=new Form(Role.ATTACK,movement,attack);
    }
    Form form(Role role){return role==Role.DEFENSE?defense:attack;}
    String key(String suffix){return "fvs_unit_"+id+"_"+suffix;}
    static FvsUnit byId(String id){for(FvsUnit unit:values())if(unit.id.equals(id))return unit;return null;}
    static Faction faction(CvsRoute route){return route.mentor==CvsCampaign.CHATS?Faction.FREEDOM:Faction.SAFETY;}
    static Role role(CvsRoute route){return route.mode==CvsCampaign.CHATS?Role.DEFENSE:Role.ATTACK;}
    static java.util.List<FvsUnit> army(Faction faction){
        java.util.ArrayList<FvsUnit> list=new java.util.ArrayList<>();
        for(FvsUnit unit:values())if(unit.faction==faction)list.add(unit);
        return java.util.Collections.unmodifiableList(list);
    }
}
