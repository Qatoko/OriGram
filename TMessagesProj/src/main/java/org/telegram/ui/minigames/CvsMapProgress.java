package org.telegram.ui.minigames;

/** Presentation state derived from authoritative campaign progress. */
final class CvsMapProgress {
    enum State { COMPLETE, NEXT, LOCKED }
    private CvsMapProgress(){}
    static State state(CvsStoryLevel level,CvsCampaignProgress progress){
        if(level==null||!level.available(progress))return State.LOCKED;
        return level.number<=progress.completed?State.COMPLETE:State.NEXT;
    }
    static boolean connected(CvsStoryLevel from,CvsStoryLevel to,CvsCampaignProgress progress){
        return state(from,progress)==State.COMPLETE&&state(to,progress)!=State.LOCKED;
    }
}
