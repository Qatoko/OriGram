package org.telegram.ui.minigames;

/** Dimensions in dp, based on the actual available content area, not device type. */
final class FvsLayoutMetrics {
    private FvsLayoutMetrics(){}
    static int sideWidth(float width,float height){
        if(width<=0||height<=0)return 104;
        // Limit side panels to 17% each. Tall content can support larger cards.
        float preferred=Math.max(84,Math.min(144,104+(height-330)*.13f));
        return Math.max(48,Math.round(Math.min(preferred,width*.17f)));
    }
    static boolean compact(float height){return height>0&&height<320;}
    static int header(float height){return compact(height)?38:44;}
    static int footer(float height){return compact(height)?32:40;}
    static int battleHeader(float height){return compact(height)?34:40;}
    static int battleRackHeight(float height){return Math.max(56,Math.min(86,Math.round(height*.21f)));}
    static int battleCardWidth(float rackHeight){return Math.max(44,Math.min(68,Math.round(rackHeight*.83f)));}
    static int battleEconomyWidth(float width,boolean attack){
        return Math.max(attack?130:122,Math.min(attack?245:210,Math.round(width*(attack?.32f:.29f))));
    }
    static int bankButton(float height,boolean primary){return compact(height)?(primary?38:32):(primary?48:38);}
}
