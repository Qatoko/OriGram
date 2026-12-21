package org.telegram.ui.minigames;

/** Permanent upgrades are separated by faction and tactical role. Prices are pilot tuning. */
final class FvsRoomUpgrade {
    enum Kind { SUPPLY, RELOAD }
    static final int MAX=3;
    private FvsRoomUpgrade(){}
    static int level(int value){return Math.max(0,Math.min(MAX,value));}
    static int price(int current){return current<0||current>=MAX?0:5*(current+1);}
    static String key(FvsCurrency currency,FvsUnit.Role role,Kind kind){
        return "room_"+currency.id+"_"+(role==FvsUnit.Role.DEFENSE?"defense":"attack")+"_"+(kind==Kind.SUPPLY?"supply":"reload");
    }
    static int supply(int current){return 25*level(current);}
    static float reload(float base,int current){return Math.max(.5f,base-.25f*level(current));}
}
