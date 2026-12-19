package org.telegram.ui.minigames;

/** Appendable catalog, separate from the old stress-test level.
 * Row masks use the five stable logical rows, far to near. */
enum CvsStoryLevel {
    DAY_1(1,0b00100,150,25,"BLOGGER",true),
    DAY_2(2,0b01110,200,40,"ADMIN",true),
    DAY_3(3,0b11111,250,60,"FLOODER",true),
    DAY_4(4,0b11111,250,80,"STICKER",false),
    DAY_5(5,0b11111,250,100,"MODERATOR",false),
    DAY_6(6,0b11111,250,125,"VOICE",false);

    final int number,mask,initialStars,coins;
    final String rewardClass;
    final boolean playable;
    CvsStoryLevel(int number,int mask,int initialStars,int coins,String rewardClass,boolean playable) {
        this.number=number;this.mask=mask;this.initialStars=initialStars;this.coins=coins;
        this.rewardClass=rewardClass;this.playable=playable;
    }
    boolean available(CvsCampaignProgress progress) {
        return playable && progress!=null && progress.campaign==CvsCampaign.CHATS
                && number<=progress.completed+1;
    }
    boolean includesClass(String role) {
        if("WRITER".equals(role))return true;
        for(CvsStoryLevel level:values())if(level.number<number && level.rewardClass.equals(role))return true;
        return false;
    }
}
