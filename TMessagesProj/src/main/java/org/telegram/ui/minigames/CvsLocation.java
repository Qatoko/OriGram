package org.telegram.ui.minigames;

/** Presentation only: does not modify lane masks, water, fog or combat rules. */
enum CvsLocation {
    COURTYARD, HOUSE, ROOFTOP, CANAL, SERVER_ROOM;
    static CvsLocation defense(CvsStoryLevel story){
        if(story==null)return COURTYARD;
        int n=story.number;
        return n<=6?COURTYARD:n<=16?HOUSE:n<=26?ROOFTOP:n<=36?CANAL:SERVER_ROOM;
    }
    static CvsLocation attack(int mission){
        if(mission<=2)return COURTYARD;
        if(mission<=4)return HOUSE;
        if(mission==5)return ROOFTOP;
        if(mission==6)return CANAL;
        return SERVER_ROOM;
    }
}
