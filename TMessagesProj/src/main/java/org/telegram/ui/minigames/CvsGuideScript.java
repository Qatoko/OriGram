package org.telegram.ui.minigames;

/** Local, level-specific briefings, independent of the combat simulation. */
final class CvsGuideScript {
    private static final String[][] INTRO={
            {"pvs_guide_1a","pvs_guide_1b","pvs_guide_1c"},
            {"pvs_guide_2a","pvs_guide_2b"},
            {"pvs_guide_3a","pvs_guide_3b"},
            {"pvs_guide_4a","pvs_guide_4b"},
            {"pvs_guide_5a","pvs_guide_5b"},
            {"pvs_guide_6a","pvs_guide_6b"}
    };
    static int pageCount(CvsStoryLevel level) {
        return level!=null&&level.plan!=null?2:level==null || level.number<1 || level.number>INTRO.length?0:INTRO[level.number-1].length;
    }
    static String page(CvsStoryLevel level,int index) {
        if(index<0 || index>=pageCount(level))return null;
        if(level.plan!=null)return index==0?"pvs_plan_"+level.number:"pvs_rules_"+level.chapter();
        return INTRO[level.number-1][index];
    }
    static String victory(CvsStoryLevel level) {
        return pageCount(level)==0?null:level.plan!=null?"pvs_win_"+level.number:"pvs_guide_win_"+level.number;
    }
    static boolean shouldBrief(CvsStoryLevel level,CvsCampaignProgress progress) {
        return pageCount(level)>0 && level.available(progress) && level.number>progress.completed;
    }
    private CvsGuideScript(){}
}
