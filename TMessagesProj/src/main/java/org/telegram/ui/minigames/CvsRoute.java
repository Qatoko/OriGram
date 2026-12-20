package org.telegram.ui.minigames;

/** Mentor and battle role are orthogonal. Legacy saves keep their original keys. */
enum CvsRoute {
    FREEDOM_DEFENSE(CvsCampaign.CHATS, CvsCampaign.CHATS, true),
    FREEDOM_ATTACK(CvsCampaign.BOTS, CvsCampaign.CHATS, false),
    SAFETY_DEFENSE(CvsCampaign.CHATS, CvsCampaign.BOTS, false),
    SAFETY_ATTACK(CvsCampaign.BOTS, CvsCampaign.BOTS, true);

    final CvsCampaign mode, mentor;
    final boolean legacy;
    CvsRoute(CvsCampaign mode, CvsCampaign mentor, boolean legacy) {
        this.mode=mode; this.mentor=mentor; this.legacy=legacy;
    }
    String keySuffix(CvsCampaign campaign) {
        return legacy ? campaign.id : campaign.id+"_"+(mentor==CvsCampaign.CHATS?"freedom":"safety");
    }
    String ideology() { return mentor==CvsCampaign.CHATS?"fvs_freedom":"fvs_safety"; }
    String role() { return mode==CvsCampaign.CHATS?"fvs_defense":"fvs_attack"; }
    String guide() { return mentor.guide; }
    String dialogueName() { return guide(); }
    private String storyPrefix() {
        return "fvs_"+(mentor==CvsCampaign.CHATS?"freedom":"safety")+"_"+(mode==CvsCampaign.CHATS?"defense":"attack");
    }
    String missionTitle(int mission) {
        if(mode!=CvsCampaign.BOTS||mission<1||mission>CvsRaid.MISSIONS)throw new IllegalArgumentException("Invalid raid");
        return storyPrefix()+"_mission_"+mission;
    }
    // A small number of milestones carry the narrative; ordinary tactical text stays shared.
    String milestone(int level) {
        if(mode==CvsCampaign.CHATS){
            if(level!=6&&level!=16&&level!=26&&level!=36&&level!=46)return null;
        }else if(level!=2&&level!=4&&level!=6&&level!=8)return null;
        return storyPrefix()+"_after_"+level;
    }
    // Story identity follows both axes, never the legacy unit names.
    String opening() {
        switch(this){
            case FREEDOM_DEFENSE: return "fvs_open_freedom_defense";
            case FREEDOM_ATTACK: return "fvs_open_freedom_attack";
            case SAFETY_DEFENSE: return "fvs_open_safety_defense";
            case SAFETY_ATTACK: return "fvs_open_safety_attack";
            default: throw new AssertionError(this);
        }
    }
}
