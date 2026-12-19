package org.telegram.ui.minigames;

/** Visible map positions are independent of stable saved story IDs. */
final class CvsCampaignStops {
    private static final int[] AFTER={6,16,26,36};
    private CvsCampaignStops(){}
    static int after(int level){
        for(int i=0;i<AFTER.length;i++)if(AFTER[i]==level)return i+2;
        return level==CvsStoryLevel.values().length?1:0;
    }
    static int displayNumber(int level){
        int n=level;for(int a:AFTER)if(a<level)n++;return n;
    }
    static boolean available(int mode,CvsCampaignProgress progress){
        if(progress==null||progress.campaign!=CvsCampaign.CHATS)return false;
        int required=mode==1?CvsStoryLevel.values().length:mode>=2&&mode<=5?AFTER[mode-2]:Integer.MAX_VALUE;
        return progress.completed>=required;
    }
}
