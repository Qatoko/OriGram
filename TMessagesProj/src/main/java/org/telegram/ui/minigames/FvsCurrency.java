package org.telegram.ui.minigames;

/** Persistent faction currencies are independent of tactical stars and Wi-Fi. */
enum FvsCurrency {
    KEYS("keys","pvs_keys",0xff86d0b1),
    EYES("eyes","pvs_eyes",0xffddbc8b);
    final String id,title;
    final int tint;
    FvsCurrency(String id,String title,int tint){this.id=id;this.title=title;this.tint=tint;}
    static FvsCurrency of(FvsUnit.Faction faction){return faction==FvsUnit.Faction.FREEDOM?KEYS:EYES;}
}
